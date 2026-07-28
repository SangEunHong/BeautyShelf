package com.beautyshelf.chatbot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductService;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.ProductType;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

public class KakaoChatbotServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
        Instant.parse("2026-07-01T00:00:00Z"),
        ZoneId.of("Asia/Seoul")
    );

    private final ChatbotConnectionCodeRepository connectionCodeRepository = mock(ChatbotConnectionCodeRepository.class);
    private final ChatbotConversationLogRepository conversationLogRepository = mock(ChatbotConversationLogRepository.class);
    private final KakaoChatbotUserRepository kakaoChatbotUserRepository = mock(KakaoChatbotUserRepository.class);
    private final ProductService productService = mock(ProductService.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ProductUnitRepository productUnitRepository = mock(ProductUnitRepository.class);
    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);

    private KakaoChatbotService kakaoChatbotService;

    @BeforeEach
    void setUp() {
        kakaoChatbotService = new KakaoChatbotService(
            connectionCodeRepository,
            conversationLogRepository,
            kakaoChatbotUserRepository,
            productService,
            productRepository,
            productUnitRepository,
            categoryRepository,
            userRepository,
            FIXED_CLOCK,
            "https://pf.kakao.com/beautyshelf",
            "http://localhost:5173"
        );
    }

    @Test
    public void issueConnectionCodeExpiresInTenMinutes() {
        User user = userWithId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(connectionCodeRepository.existsByCode(any())).thenReturn(false);
        when(connectionCodeRepository.save(any(ChatbotConnectionCode.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ChatbotConnectionCodeResponse response = kakaoChatbotService.issueConnectionCode(1L);

        assertThat(response.code()).hasSize(6);
        assertThat(response.expiresAt()).isEqualTo(LocalDateTime.now(FIXED_CLOCK).plusMinutes(10));
    }

    @Test
    public void skillConnectsBotUserKeyWithConnectionCode() {
        User user = userWithId(10L);
        ChatbotConnectionCode code = new ChatbotConnectionCode(
            user,
            "A7K29P",
            LocalDateTime.now(FIXED_CLOCK).plusMinutes(10)
        );
        when(connectionCodeRepository.findByCode("A7K29P")).thenReturn(Optional.of(code));
        when(kakaoChatbotUserRepository.findByBotUserKey("bot-user-1")).thenReturn(Optional.empty());
        when(kakaoChatbotUserRepository.findByUserId(10L)).thenReturn(Optional.empty());
        when(kakaoChatbotUserRepository.save(any(KakaoChatbotUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        KakaoSkillResponse response = kakaoChatbotService.handleSkill(skillRequest("bot-user-1", "연결 A7K29P"));

        assertThat(simpleText(response)).contains("연결이 완료");
        assertThat(code.isUsable(LocalDateTime.now(FIXED_CLOCK))).isFalse();
        verify(kakaoChatbotUserRepository).save(any(KakaoChatbotUser.class));
        verify(conversationLogRepository).save(any(ChatbotConversationLog.class));
    }

    @Test
    public void skillGuidesWhenConnectionCodeIsMissing() {
        KakaoSkillResponse response = kakaoChatbotService.handleSkill(skillRequest("bot-user-1", "연결"));

        assertThat(simpleText(response)).contains("‘연결’ 다음에 한 칸");
        assertThat(simpleText(response)).contains("예) 연결 ABC123");
    }

    @Test
    public void skillGuidesMalformedConnectionCommand() {
        when(kakaoChatbotUserRepository.findByBotUserKeyAndActiveTrue("bot-user-1")).thenReturn(Optional.empty());

        KakaoSkillResponse response = kakaoChatbotService.handleSkill(skillRequest("bot-user-1", "연결코드 ABC123"));

        assertThat(simpleText(response)).contains("‘연결’ 다음에 한 칸");
        assertThat(simpleText(response)).contains("예) 연결 ABC123");
    }

    @Test
    public void skillValidatesProvidedConnectionCodeInsteadOfShowingTheGuide() {
        when(connectionCodeRepository.findByCode("ABC123")).thenReturn(Optional.empty());

        KakaoSkillResponse response = kakaoChatbotService.handleSkill(skillRequest("bot-user-1", "연결 ABC123"));

        assertThat(simpleText(response)).contains("올바르지 않거나 만료");
        assertThat(simpleText(response)).doesNotContain("예) 연결 ABC123");
    }

    @Test
    public void skillRejectsExpiredConnectionCode() {
        User user = userWithId(10L);
        ChatbotConnectionCode code = new ChatbotConnectionCode(
            user,
            "A7K29P",
            LocalDateTime.now(FIXED_CLOCK).minusSeconds(1)
        );
        when(connectionCodeRepository.findByCode("A7K29P")).thenReturn(Optional.of(code));

        KakaoSkillResponse response = kakaoChatbotService.handleSkill(skillRequest("bot-user-1", "연결 A7K29P"));

        assertThat(simpleText(response)).contains("만료");
    }

    @Test
    public void skillGuidesUnconnectedProductListRequestWithTheExactConnectionFormat() {
        when(kakaoChatbotUserRepository.findByBotUserKeyAndActiveTrue("bot-user-1")).thenReturn(Optional.empty());

        KakaoSkillResponse response = kakaoChatbotService.handleSkill(skillRequest("bot-user-1", "내 제품 목록"));

        assertThat(simpleText(response)).contains("‘연결’ 다음에 한 칸");
        assertThat(simpleText(response)).contains("예) 연결 ABC123");
        assertThat(simpleText(response)).doesNotContain("`연결 코드`");
        assertThat(webButtonUrl(response)).isEqualTo("http://localhost:5173");
    }

    @Test
    public void skillReturnsExpiringProductsForConnectedUser() {
        User user = userWithId(20L);
        KakaoChatbotUser chatbotUser = new KakaoChatbotUser(user, "bot-user-1", LocalDateTime.now(FIXED_CLOCK));
        ProductUnit unit = productUnit(user, "라네즈", "크림", LocalDate.now(FIXED_CLOCK).plusDays(7));
        when(kakaoChatbotUserRepository.findByBotUserKeyAndActiveTrue("bot-user-1")).thenReturn(Optional.of(chatbotUser));
        when(productUnitRepository.findByProductUserId(20L)).thenReturn(List.of(unit));

        KakaoSkillResponse response = kakaoChatbotService.handleSkill(skillRequest("bot-user-1", "임박 제품 알려줘"));

        assertThat(simpleText(response)).contains("임박 제품");
        assertThat(simpleText(response)).contains("라네즈 크림");
        assertThat(simpleText(response)).contains("D-7");
        assertThat(webButtonUrl(response)).isEqualTo("http://localhost:5173");
    }

    private KakaoSkillRequest skillRequest(String botUserKey, String utterance) {
        return new KakaoSkillRequest(
            new KakaoSkillRequest.Intent("intent-id", "테스트 intent"),
            new KakaoSkillRequest.UserRequest(
                "Asia/Seoul",
                null,
                null,
                utterance,
                new KakaoSkillRequest.KakaoUser(botUserKey, "botUserKey", null)
            )
        );
    }

    private ProductUnit productUnit(User user, String brand, String productName, LocalDate expirationDate) {
        Product product = new Product(
            user,
            null,
            ProductType.NORMAL,
            brand,
            productName,
            null,
            12,
            null,
            null,
            null
        );
        ProductUnit unit = new ProductUnit(expirationDate, null, null);
        product.addUnit(unit);
        return unit;
    }

    private User userWithId(Long id) {
        User user = new User("user" + id + "@example.com", "password", "User" + id, LoginType.LOCAL);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private String simpleText(KakaoSkillResponse response) {
        return response.template().outputs().get(0).simpleText().text();
    }

    private String webButtonUrl(KakaoSkillResponse response) {
        return response.template().outputs().get(1).basicCard().buttons().get(0).webLinkUrl();
    }
}
