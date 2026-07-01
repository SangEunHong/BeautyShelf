package com.beautyshelf.chatbot;

import com.beautyshelf.product.ProductExpirationCalculator;
import com.beautyshelf.product.ProductExpirationInfo;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
    private final ProductUnitRepository productUnitRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String channelUrl;
    private final String webAppUrl;

    public KakaoChatbotService(
        ChatbotConnectionCodeRepository connectionCodeRepository,
        ChatbotConversationLogRepository conversationLogRepository,
        KakaoChatbotUserRepository kakaoChatbotUserRepository,
        ProductUnitRepository productUnitRepository,
        UserRepository userRepository,
        Clock clock,
        @Value("${app.kakao.chatbot.channel-url}") String channelUrl,
        @Value("${app.web.app-url}") String webAppUrl
    ) {
        this.connectionCodeRepository = connectionCodeRepository;
        this.conversationLogRepository = conversationLogRepository;
        this.kakaoChatbotUserRepository = kakaoChatbotUserRepository;
        this.productUnitRepository = productUnitRepository;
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

        return KakaoSkillResponse.textWithWebButton(result.text(), webAppUrl);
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

    private SkillResult routeSkill(String botUserKey, String utterance) {
        String normalized = utterance.toLowerCase(Locale.KOREAN);
        if (normalized.startsWith("연결")) {
            return connect(botUserKey, utterance);
        }

        Optional<KakaoChatbotUser> chatbotUser = findActiveChatbotUser(botUserKey);
        if (chatbotUser.isEmpty()) {
            return new SkillResult(null, "아직 BeautyShelf 계정과 연결되지 않았어요.\n웹앱에서 챗봇 연결 코드를 발급받은 뒤 `연결 코드` 형식으로 입력해 주세요.");
        }

        User user = chatbotUser.get().getUser();
        if (normalized.contains("임박")) {
            return new SkillResult(user, summarizeUnits(user.getId(), "임박 제품", this::isExpiring));
        }
        if (normalized.contains("만료")) {
            return new SkillResult(user, summarizeUnits(user.getId(), "만료 제품", this::isExpired));
        }
        if (normalized.contains("사용중") || normalized.contains("사용 중")) {
            return new SkillResult(user, summarizeUnits(user.getId(), "사용중 제품", unit -> unit.getUsageStatus() == UsageStatus.IN_USE));
        }
        if (normalized.contains("오늘") || normalized.contains("먼저") || normalized.contains("뭐부터")) {
            return new SkillResult(user, summarizeUnits(user.getId(), "오늘 먼저 써야 할 제품", this::isActiveUnit));
        }

        return new SkillResult(user, "이렇게 물어볼 수 있어요.\n- 임박 제품 알려줘\n- 만료 제품 보여줘\n- 사용중인 제품 보여줘\n- 오늘 뭐부터 써야 해?");
    }

    private SkillResult connect(String botUserKey, String utterance) {
        if (!StringUtils.hasText(botUserKey)) {
            return new SkillResult(null, "카카오톡 사용자 식별값을 확인하지 못했어요. 잠시 후 다시 시도해 주세요.");
        }

        String code = extractConnectionCode(utterance);
        if (!StringUtils.hasText(code)) {
            return new SkillResult(null, "연결 코드를 함께 입력해 주세요. 예: 연결 A7K29P");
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

    private Optional<KakaoChatbotUser> findActiveChatbotUser(String botUserKey) {
        if (!StringUtils.hasText(botUserKey)) {
            return Optional.empty();
        }
        return kakaoChatbotUserRepository.findByBotUserKeyAndActiveTrue(botUserKey);
    }

    private String summarizeUnits(Long userId, String title, UnitPredicate predicate) {
        List<ProductUnit> units = productUnitRepository.findByProductUserId(userId)
            .stream()
            .filter(predicate::matches)
            .sorted(Comparator.comparing(unit -> ProductExpirationCalculator.calculate(unit, LocalDate.now(clock)).recommendedUseByDate()))
            .limit(MAX_RESPONSE_ITEMS)
            .toList();

        if (units.isEmpty()) {
            return title + "이(가) 없어요.";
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
        return builder.toString().trim();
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
        String brand = unit.getProduct().getBrand();
        String productName = unit.getProduct().getProductName();
        String shadeName = unit.getProduct().getShadeName();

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

    private record SkillResult(User user, String text) {
    }

    @FunctionalInterface
    private interface UnitPredicate {
        boolean matches(ProductUnit unit);
    }
}
