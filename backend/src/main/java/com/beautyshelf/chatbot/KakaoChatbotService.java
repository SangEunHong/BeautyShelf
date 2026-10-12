package com.beautyshelf.chatbot;

import com.beautyshelf.category.Category;
import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductCreateRequest;
import com.beautyshelf.product.ProductExpirationCalculator;
import com.beautyshelf.product.ProductExpirationInfo;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductService;
import com.beautyshelf.product.ProductType;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRequest;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class KakaoChatbotService {

    private static final int CONNECTION_CODE_LENGTH = 6;
    private static final int CONNECTION_CODE_EXPIRES_MINUTES = 10;
    private static final int MAX_RESPONSE_ITEMS = 5;
    private static final int EXPIRING_DAYS = 30;
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final ChatbotConnectionCodeRepository connectionCodeRepository;
    private final ChatbotConversationLogRepository conversationLogRepository;
    private final KakaoChatbotUserRepository kakaoChatbotUserRepository;
    private final ProductService productService;
    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String channelUrl;
    private final String webAppUrl;

    public KakaoChatbotService(
        ChatbotConnectionCodeRepository connectionCodeRepository,
        ChatbotConversationLogRepository conversationLogRepository,
        KakaoChatbotUserRepository kakaoChatbotUserRepository,
        ProductService productService,
        ProductRepository productRepository,
        ProductUnitRepository productUnitRepository,
        CategoryRepository categoryRepository,
        UserRepository userRepository,
        Clock clock,
        @Value("${app.kakao.chatbot.channel-url}") String channelUrl,
        @Value("${app.web.app-url}") String webAppUrl
    ) {
        this.connectionCodeRepository = connectionCodeRepository;
        this.conversationLogRepository = conversationLogRepository;
        this.kakaoChatbotUserRepository = kakaoChatbotUserRepository;
        this.productService = productService;
        this.productRepository = productRepository;
        this.productUnitRepository = productUnitRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.channelUrl = channelUrl;
        this.webAppUrl = webAppUrl;
    }

    @Transactional
    public ChatbotConnectionCodeResponse issueConnectionCode(Long userId) {
        User user = getUser(userId);
        LocalDateTime expiresAt = now().plusMinutes(CONNECTION_CODE_EXPIRES_MINUTES);
        ChatbotConnectionCode connectionCode = connectionCodeRepository.save(new ChatbotConnectionCode(
            user,
            generateUniqueCode(),
            expiresAt
        ));

        return new ChatbotConnectionCodeResponse(connectionCode.getCode(), connectionCode.getExpiresAt());
    }

    @Transactional
    public KakaoSkillResponse handleSkill(KakaoSkillRequest request) {
        String utterance = request.utterance().trim();
        String botUserKey = request.botUserKey();
        String intentName = request.intentName();

        SkillResult result = routeSkill(botUserKey, utterance);
        saveConversationLog(result.user(), botUserKey, utterance, intentName, result.text());

        if (result.response() != null) {
            return result.response();
        }
        return KakaoSkillResponse.textWithWebButton(
            result.text(), webAppUrl, thumbnailImageUrl(result.thumbnailImageUrl())
        );
    }

    @Transactional
    public void disconnect(Long userId) {
        kakaoChatbotUserRepository.findByUserId(userId)
            .filter(KakaoChatbotUser::isActive)
            .ifPresent(user -> user.disconnect(now()));
    }

    @Transactional(readOnly = true)
    public KakaoChannelUrlResponse getChannelUrl() {
        return new KakaoChannelUrlResponse(channelUrl);
    }

    private String normalize(String utterance) {
        return utterance.toLowerCase(Locale.KOREAN).replaceAll("\\s+", " ").trim();
    }

    private SkillResult routeSkill(String botUserKey, String utterance) {
        String normalized = normalize(utterance);
        if (isDisconnectCommand(normalized)) {
            return disconnectByBotUserKey(botUserKey);
        }
        if (isConnectionStatusCommand(normalized)) {
            return connectionStatus(botUserKey);
        }
        if (isConnectionCommand(normalized)) {
            return connect(botUserKey, utterance);
        }
        if (isQuickRegistrationHelpCommand(normalized)) {
            return quickRegistrationHelp(null);
        }
        if (isRegistrationGuideCommand(normalized)) {
            return registrationGuide(null);
        }

        Optional<KakaoChatbotUser> chatbotUser = findActiveChatbotUser(botUserKey);
        if (chatbotUser.isEmpty()) {
            return connectionRequiredResult();
        }

        User user = chatbotUser.get().getUser();
        if (isQuickRegistrationCommand(normalized)) {
            return registerQuickProduct(user, utterance);
        }
        if (isProductListCommand(normalized)) {
            return summarizeProducts(user.getId());
        }
        if (normalized.contains("임박")) {
            return summarizeUnits(user, "임박 제품", this::isExpiring);
        }
        if (normalized.contains("만료")) {
            return summarizeUnits(user, "만료 제품", this::isExpired);
        }
        if (normalized.contains("사용중") || normalized.contains("사용 중")) {
            return summarizeUnits(user, "사용중 제품", unit -> unit.getUsageStatus() == UsageStatus.IN_USE);
        }
        if (normalized.contains("오늘") || normalized.contains("먼저") || normalized.contains("뭐부터")) {
            return summarizeUnits(user, "오늘 먼저 써야 할 제품", this::isActiveUnit);
        }

        return new SkillResult(user, "이렇게 물어볼 수 있어요.\n- 임박 제품 알려줘\n- 만료 제품 보여줘\n- 사용중인 제품 보여줘\n- 오늘 뭐부터 써야 해?\n- 내 제품 목록\n- 제품 등록");
    }

    private boolean isConnectionCommand(String normalized) {
        return normalized.equals("연결") || normalized.startsWith("연결 ");
    }

    private boolean isConnectionStatusCommand(String normalized) {
        return normalized.contains("연결 상태")
            || normalized.contains("계정 연결 상태")
            || normalized.contains("연결됐어")
            || normalized.contains("챗봇 연결 확인")
            || normalized.contains("내 계정 연결해줘")
            || normalized.contains("계정 연결하고싶어")
            || normalized.contains("계정 연결하고 싶어");
    }

    private boolean isDisconnectCommand(String normalized) {
        return normalized.contains("연결 해제")
            || normalized.contains("챗봇 연결 해제")
            || normalized.contains("계정 연결 끊기");
    }

    private boolean isRegistrationGuideCommand(String normalized) {
        return normalized.equals("제품 등록")
            || normalized.equals("화장품 등록")
            || normalized.equals("제품 추가")
            || normalized.equals("화장품 추가")
            || normalized.contains("제품 등록")
            || normalized.contains("화장품 등록")
            || normalized.contains("제품 추가")
            || normalized.contains("화장품 추가");
    }

    private boolean isQuickRegistrationHelpCommand(String normalized) {
        return normalized.contains("간편 등록 방법")
            || normalized.contains("간편등록 방법")
            || normalized.contains("챗봇 등록 방법");
    }

    private boolean isQuickRegistrationCommand(String normalized) {
        return normalized.startsWith("간편등록") || normalized.startsWith("간편 등록");
    }

    private boolean isProductListCommand(String normalized) {
        return normalized.contains("내 제품 목록")
            || normalized.contains("제품 목록")
            || normalized.contains("등록한 제품")
            || normalized.contains("내 화장품");
    }

    private SkillResult connect(String botUserKey, String utterance) {
        if (!StringUtils.hasText(botUserKey)) {
            return new SkillResult(null, "카카오톡 사용자 식별값을 확인하지 못했어요. 잠시 후 다시 시도해 주세요.");
        }

        String code = extractConnectionCode(utterance);
        if (!StringUtils.hasText(code)) {
            return new SkillResult(null, connectionGuideMessage());
        }

        LocalDateTime now = now();
        Optional<ChatbotConnectionCode> connectionCode = connectionCodeRepository.findByCode(code.toUpperCase(Locale.ROOT));
        if (connectionCode.isEmpty() || !connectionCode.get().isUsable(now)) {
            return new SkillResult(null, "연결 코드가 올바르지 않거나 만료되었어요. 웹앱에서 새 코드를 발급받아 주세요.");
        }

        User user = connectionCode.get().getUser();
        Optional<KakaoChatbotUser> existingByBotUserKey = kakaoChatbotUserRepository.findByBotUserKey(botUserKey);
        if (existingByBotUserKey.isPresent() && !existingByBotUserKey.get().getUser().getId().equals(user.getId())) {
            return new SkillResult(null, "이 카카오톡 계정은 이미 다른 BeautyShelf 계정에 연결되어 있어요.");
        }

        KakaoChatbotUser chatbotUser = kakaoChatbotUserRepository.findByUserId(user.getId())
            .orElseGet(() -> new KakaoChatbotUser(user, botUserKey, now));
        chatbotUser.reconnect(user, botUserKey, now);
        kakaoChatbotUserRepository.save(chatbotUser);
        connectionCode.get().markUsed(now);

        return new SkillResult(user, "BeautyShelf 계정 연결이 완료되었어요. 이제 카카오톡에서 제품 기한을 조회할 수 있어요.");
    }

    private SkillResult connectionStatus(String botUserKey) {
        Optional<KakaoChatbotUser> chatbotUser = findActiveChatbotUser(botUserKey);
        if (chatbotUser.isEmpty()) {
            return connectionRequiredResult();
        }

        return new SkillResult(
            chatbotUser.get().getUser(),
            "BeautyShelf 계정과 연결되어 있어요. 이제 제품 기한 조회와 간편 등록을 사용할 수 있어요."
        );
    }

    private SkillResult disconnectByBotUserKey(String botUserKey) {
        Optional<KakaoChatbotUser> chatbotUser = findActiveChatbotUser(botUserKey);
        if (chatbotUser.isEmpty()) {
            return new SkillResult(null, "현재 연결된 BeautyShelf 계정이 없어요.");
        }

        chatbotUser.get().disconnect(now());
        return new SkillResult(chatbotUser.get().getUser(), "챗봇 연결을 해제했어요. 다시 사용하려면 웹앱에서 새 연결 코드를 발급받아 주세요.");
    }

    private SkillResult connectionRequiredResult() {
        return new SkillResult(null, connectionGuideMessage());
    }

    private String connectionGuideMessage() {
        return "웹앱에서 연결 코드를 발급받은 뒤,\n"
            + "‘연결’ 다음에 한 칸을 띄우고 발급받은 코드를 입력해 주세요.\n\n"
            + "예) 연결 ABC123";
    }

    private SkillResult registrationGuide(User user) {
        String text = "간단한 제품 등록은 챗봇에서 할 수 있어요.\n"
            + "이미지, 카테고리, 색상/호수 등 자세한 정보를 넣고 싶다면 웹앱에서 등록해야합니다.";

        return new SkillResult(
            user,
            text,
            KakaoSkillResponse.textWithBasicCard(
                text,
                "제품 등록",
                "간편 등록 방법을 보거나 웹앱 제품 등록 화면으로 이동할 수 있어요.",
                List.of(
                    KakaoSkillResponse.Button.message("간편 등록 방법 보기", "간편 등록 방법"),
                    KakaoSkillResponse.Button.webLink("제품 등록하러 가기", webAppPath("/products/new"))
                ),
                thumbnailImageUrl(null)
            )
        );
    }

    private SkillResult quickRegistrationHelp(User user) {
        String text = "간편 등록은 아래 형식으로 입력해 주세요.\n\n"
            + "미개봉:\n"
            + "간편등록 브랜드 / 제품명 / 유통기한 / 수량 / 미개봉\n\n"
            + "사용중:\n"
            + "간편등록 브랜드 / 제품명 / 유통기한 / 수량 / 사용중 / 개봉일\n\n"
            + "예시:\n"
            + "간편등록 롬앤 / 쥬시래스팅틴트 / 2027-12-31 / 2개 / 미개봉\n"
            + "간편등록 스킨푸드 / 당근패드 / 2027-12-31 / 1개 / 사용중 / 2026-07-07";

        return new SkillResult(
            user,
            text,
            KakaoSkillResponse.textWithBasicCard(
                text,
                "간편 등록 방법",
                "자세한 정보와 이미지는 웹앱에서 추가할 수 있어요.",
                List.of(KakaoSkillResponse.Button.webLink("제품 등록하러 가기", webAppPath("/products/new"))),
                thumbnailImageUrl(null)
            )
        );
    }

    private SkillResult registerQuickProduct(User user, String utterance) {
        try {
            QuickRegistrationCommand command = parseQuickRegistration(utterance);
            Long categoryId = findDefaultUnclassifiedCategoryId()
                .orElseThrow(() -> new IllegalStateException("Default category not found."));

            List<ProductUnitRequest> units = new ArrayList<>();
            for (int index = 0; index < command.quantity(); index++) {
                units.add(new ProductUnitRequest(
                    command.expirationDate(),
                    command.usageStatus(),
                    command.openedDate(),
                    null,
                    null
                ));
            }

            productService.createProductForInternalFallback(
                user.getId(),
                new ProductCreateRequest(
                    ProductType.NORMAL,
                    command.brand(),
                    command.productName(),
                    null,
                    categoryId,
                    command.quantity(),
                    null,
                    null,
                    null,
                    null,
                    units
                )
            );

            String text = formatProductDisplayName(command.brand(), command.productName(), null)
                + " " + command.quantity() + "개를 등록했어요.\n"
                + "이미지, 카테고리, 색상/호수는 웹앱에서 더 자세히 수정할 수 있어요.";
            return new SkillResult(
                user,
                text,
                KakaoSkillResponse.textWithBasicCard(
                    text,
                    "간편 등록 완료",
                    "등록한 제품을 웹앱에서 확인하고 추가 정보를 채워보세요.",
                    List.of(KakaoSkillResponse.Button.webLink("제품 보러가기", webAppPath("/products"))),
                    thumbnailImageUrl(null)
                )
            );
        } catch (IllegalArgumentException | IllegalStateException exception) {
            String text = exception.getMessage() + "\n\n간편 등록이 어렵다면 웹앱에서 등록해 주세요.";
            return new SkillResult(
                user,
                text,
                KakaoSkillResponse.textWithBasicCard(
                    text,
                    "제품 등록 안내",
                    "웹앱에서는 이미지, 카테고리, 색상/호수까지 함께 등록할 수 있어요.",
                    List.of(
                        KakaoSkillResponse.Button.message("간편 등록 방법 보기", "간편 등록 방법"),
                        KakaoSkillResponse.Button.webLink("제품 등록하러 가기", webAppPath("/products/new"))
                    ),
                    thumbnailImageUrl(null)
                )
            );
        }
    }

    private QuickRegistrationCommand parseQuickRegistration(String utterance) {
        String payload = utterance.trim()
            .replaceFirst("^간편\\s*등록\\s*", "")
            .trim();
        String[] parts = payload.split("/");
        if (parts.length != 5 && parts.length != 6) {
            throw new IllegalArgumentException("간편 등록 형식이 맞지 않아요.");
        }

        String brand = parts[0].trim();
        String productName = parts[1].trim();
        if (!StringUtils.hasText(brand) || !StringUtils.hasText(productName)) {
            throw new IllegalArgumentException("브랜드와 제품명을 입력해 주세요.");
        }

        LocalDate expirationDate = parseDate(parts[2].trim(), "유통기한");
        int quantity = parseQuantity(parts[3].trim());
        UsageStatus usageStatus = parseRegistrationStatus(parts[4].trim());
        LocalDate openedDate = null;

        if (usageStatus == UsageStatus.IN_USE) {
            if (parts.length < 6 || !StringUtils.hasText(parts[5].trim())) {
                throw new IllegalArgumentException("사용중 제품은 개봉일을 함께 입력해 주세요.");
            }
            openedDate = parseDate(parts[5].trim(), "개봉일");
        }

        return new QuickRegistrationCommand(brand, productName, expirationDate, quantity, usageStatus, openedDate);
    }

    private LocalDate parseDate(String value, String fieldName) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(fieldName + "은 yyyy-MM-dd 형식으로 입력해 주세요.");
        }
    }

    private int parseQuantity(String value) {
        String numberText = value.replace("개", "").trim();
        try {
            int quantity = Integer.parseInt(numberText);
            if (quantity < 1 || quantity > 50) {
                throw new IllegalArgumentException("수량은 1개부터 50개까지 입력할 수 있어요.");
            }
            return quantity;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("수량은 2개 또는 2처럼 입력해 주세요.");
        }
    }

    private UsageStatus parseRegistrationStatus(String value) {
        String normalized = normalize(value);
        if ("미개봉".equals(normalized)) {
            return UsageStatus.UNOPENED;
        }
        if ("사용중".equals(normalized) || "사용 중".equals(normalized)) {
            return UsageStatus.IN_USE;
        }
        throw new IllegalArgumentException("상태는 미개봉 또는 사용중만 입력할 수 있어요.");
    }

    private Optional<Long> findDefaultUnclassifiedCategoryId() {
        List<Category> categories = categoryRepository.findAll();
        Optional<Category> parentEtc = categories.stream()
            .filter(category -> category.getParentId() == null)
            .filter(category -> Category.INTERNAL_FALLBACK_NAME.equals(category.getName()))
            .findFirst();

        if (parentEtc.isEmpty()) {
            return Optional.empty();
        }

        return categories.stream()
            .filter(category -> parentEtc.get().getId().equals(category.getParentId()))
            .filter(category -> Category.INTERNAL_FALLBACK_NAME.equals(category.getName()))
            .map(Category::getId)
            .findFirst()
            .or(() -> parentEtc.map(Category::getId));
    }

    private SkillResult summarizeProducts(Long userId) {
        List<Product> products = productRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .filter(product -> product.getUnits().stream().anyMatch(this::isActiveUnit))
            .limit(MAX_RESPONSE_ITEMS)
            .toList();

        if (products.isEmpty()) {
            String text = "아직 등록된 제품이 없어요. 제품을 등록하면 카카오톡에서도 기한을 바로 확인할 수 있어요.";
            return new SkillResult(
                getUser(userId),
                text,
                KakaoSkillResponse.textWithBasicCard(
                    text,
                    "제품 등록",
                    "웹앱에서 자세한 제품 정보를 등록할 수 있어요.",
                    List.of(KakaoSkillResponse.Button.webLink("제품 등록하러 가기", webAppPath("/products/new"))),
                    thumbnailImageUrl(null)
                )
            );
        }

        StringBuilder builder = new StringBuilder("내 제품 목록\n");
        for (int index = 0; index < products.size(); index++) {
            Product product = products.get(index);
            Optional<ProductUnit> nearestUnit = product.getUnits()
                .stream()
                .filter(this::isActiveUnit)
                .min(Comparator.comparing(unit -> ProductExpirationCalculator.calculate(unit, LocalDate.now(clock)).recommendedUseByDate()));

            builder.append(index + 1)
                .append(". ")
                .append(formatProductDisplayName(product.getBrand(), product.getProductName(), product.getShadeName()))
                .append(" · 보유 ")
                .append(product.getUnits().stream().filter(this::isActiveUnit).count())
                .append("개");

            nearestUnit.ifPresent(unit -> builder
                .append(" · 가장 가까운 유통기한 ")
                .append(unit.getExpirationDate()));
            builder.append('\n');
        }

        return new SkillResult(
            getUser(userId), builder.toString().trim(), null, firstProductImage(products)
        );
    }

    private Optional<KakaoChatbotUser> findActiveChatbotUser(String botUserKey) {
        if (!StringUtils.hasText(botUserKey)) {
            return Optional.empty();
        }
        return kakaoChatbotUserRepository.findByBotUserKeyAndActiveTrue(botUserKey);
    }

    private SkillResult summarizeUnits(User user, String title, UnitPredicate predicate) {
        Long userId = user.getId();
        List<ProductUnit> units = productUnitRepository.findByProductUserId(userId)
            .stream()
            .filter(predicate::matches)
            .sorted(Comparator.comparing(unit -> ProductExpirationCalculator.calculate(unit, LocalDate.now(clock)).recommendedUseByDate()))
            .limit(MAX_RESPONSE_ITEMS)
            .toList();

        if (units.isEmpty()) {
            return new SkillResult(user, title + "이(가) 없어요.");
        }

        StringBuilder builder = new StringBuilder(title).append('\n');
        for (int index = 0; index < units.size(); index++) {
            ProductUnit unit = units.get(index);
            ProductExpirationInfo expiration = ProductExpirationCalculator.calculate(unit, LocalDate.now(clock));
            builder.append(index + 1)
                .append(". ")
                .append(formatProductName(unit))
                .append(" - ")
                .append(formatDDay(expiration.dDay()))
                .append(" (")
                .append(expiration.recommendedUseByDate())
                .append(")")
                .append('\n');
        }
        String thumbnailImageUrl = units.stream()
            .map(unit -> unit.getProduct().getImageUrl())
            .filter(StringUtils::hasText)
            .findFirst()
            .orElse(null);
        return new SkillResult(user, builder.toString().trim(), null, thumbnailImageUrl);
    }

    private String firstProductImage(List<Product> products) {
        return products.stream()
            .map(Product::getImageUrl)
            .filter(StringUtils::hasText)
            .findFirst()
            .orElse(null);
    }

    private String thumbnailImageUrl(String productImageUrl) {
        return StringUtils.hasText(productImageUrl)
            ? productImageUrl
            : webAppPath("/beautyshelf-chatbot-fallback.png");
    }

    private boolean isExpiring(ProductUnit unit) {
        ProductExpirationInfo expiration = ProductExpirationCalculator.calculate(unit, LocalDate.now(clock));
        return isActiveUnit(unit) && expiration.dDay() >= 0 && expiration.dDay() <= EXPIRING_DAYS;
    }

    private boolean isExpired(ProductUnit unit) {
        return isActiveUnit(unit) && ProductExpirationCalculator.calculate(unit, LocalDate.now(clock)).dDay() < 0;
    }

    private boolean isActiveUnit(ProductUnit unit) {
        return unit.getUsageStatus() != UsageStatus.FINISHED && unit.getUsageStatus() != UsageStatus.DISCARDED;
    }

    private String formatProductName(ProductUnit unit) {
        return formatProductDisplayName(
            unit.getProduct().getBrand(),
            unit.getProduct().getProductName(),
            unit.getProduct().getShadeName()
        );
    }

    private String formatProductDisplayName(String brand, String productName, String shadeName) {
        StringBuilder builder = new StringBuilder();
        if (StringUtils.hasText(brand)) {
            builder.append(brand).append(' ');
        }
        builder.append(productName);
        if (StringUtils.hasText(shadeName)) {
            builder.append(" (").append(shadeName).append(')');
        }
        return builder.toString();
    }

    private String webAppPath(String path) {
        String normalizedBaseUrl = webAppUrl.endsWith("/")
            ? webAppUrl.substring(0, webAppUrl.length() - 1)
            : webAppUrl;
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return normalizedBaseUrl + normalizedPath;
    }

    private String formatDDay(long dDay) {
        if (dDay == 0) {
            return "D-Day";
        }
        if (dDay > 0) {
            return "D-" + dDay;
        }
        return "만료 " + Math.abs(dDay) + "일 지남";
    }

    private String extractConnectionCode(String utterance) {
        String[] tokens = utterance.trim().split("\\s+");
        if (tokens.length < 2) {
            return null;
        }
        return tokens[1].trim();
    }

    private String generateUniqueCode() {
        String code;
        do {
            code = generateCode();
        } while (connectionCodeRepository.existsByCode(code));
        return code;
    }

    private String generateCode() {
        StringBuilder builder = new StringBuilder(CONNECTION_CODE_LENGTH);
        for (int index = 0; index < CONNECTION_CODE_LENGTH; index++) {
            builder.append(CODE_ALPHABET.charAt(secureRandom.nextInt(CODE_ALPHABET.length())));
        }
        return builder.toString();
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found."));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private void saveConversationLog(User user, String botUserKey, String utterance, String intentName, String responseText) {
        conversationLogRepository.save(new ChatbotConversationLog(
            user,
            botUserKey,
            truncate(utterance, 500),
            truncate(intentName, 100),
            responseText
        ));
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private record SkillResult(User user, String text, KakaoSkillResponse response, String thumbnailImageUrl) {
        private SkillResult(User user, String text) {
            this(user, text, null, null);
        }

        private SkillResult(User user, String text, KakaoSkillResponse response) {
            this(user, text, response, null);
        }
    }

    private record QuickRegistrationCommand(
        String brand,
        String productName,
        LocalDate expirationDate,
        int quantity,
        UsageStatus usageStatus,
        LocalDate openedDate
    ) {
    }

    @FunctionalInterface
    private interface UnitPredicate {
        boolean matches(ProductUnit unit);
    }
}
