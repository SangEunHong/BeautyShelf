package com.beautyshelf.auth.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.email.EmailMessage;
import com.beautyshelf.auth.email.EmailSender;
import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationCodeRepository;
import com.beautyshelf.auth.email.EmailVerificationCodeVerifier;
import com.beautyshelf.auth.email.EmailVerificationException;
import com.beautyshelf.auth.email.EmailVerificationPurpose;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.recovery.TokenHashUtil;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.social.SocialAccount;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(classes = KakaoAccountLinkIntegrationTest.TestApplication.class, properties = {
    "spring.datasource.url=jdbc:h2:mem:kakao_account_link;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.kakao.rest-api-key=test-public-key",
    "app.kakao.redirect-uri=http://localhost:5173/auth/kakao/callback",
    "app.kakao.auth-base-url=https://kauth.kakao.com",
    "app.kakao.account-link-valid-minutes=10"
})
class KakaoAccountLinkIntegrationTest {

    @DynamicPropertySource
    static void configureOptionalMySql(DynamicPropertyRegistry registry) {
        if (!"true".equalsIgnoreCase(System.getenv("RUN_MYSQL_AUTH_INTEGRATION"))) {
            return;
        }
        String url = requiredEnvironment("KAKAO_ACCOUNT_LINK_INTEGRATION_DB_URL");
        if (!url.matches("^jdbc:mysql://(?:localhost|127\\.0\\.0\\.1):3306/beautyshelf_kakao_account_link_integration_[a-z0-9]+(?:\\?.*)?$")) {
            throw new IllegalStateException("Kakao account link integration must use a dedicated local MySQL database.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> requiredEnvironment("AUTH_INTEGRATION_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironment("AUTH_INTEGRATION_DB_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required for MySQL auth integration tests.");
        }
        return value;
    }

    @Autowired private KakaoAuthService service;
    @Autowired private UserRepository users;
    @Autowired private SocialAccountRepository socialAccounts;
    @Autowired private KakaoAccountLinkAttemptRepository attempts;
    @Autowired private EmailVerificationCodeRepository codes;
    @Autowired private KakaoOAuthClient kakaoClient;
    @Autowired private EmailSender emailSender;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MutableClock clock;

    @BeforeEach
    void resetTestData() {
        attempts.deleteAll();
        socialAccounts.deleteAll();
        codes.deleteAll();
        users.deleteAll();
        reset(kakaoClient, emailSender, jwtTokenProvider);
        clock.reset();
        when(kakaoClient.requestToken(anyString(), anyString()))
            .thenReturn(new KakaoTokenResponse("test-kakao-token", "bearer", 3600L, null));
        when(jwtTokenProvider.createToken(any(), anyString(), anyLong())).thenReturn("test-jwt");
    }

    @Test
    void candidateRequiresEmailProofAndConsentBeforeSocialAccountOrJwt() {
        User existing = new User("local@example.test", "hash", "Local", LoginType.LOCAL);
        existing.updatePassword("updated-hash");
        existing = users.saveAndFlush(existing);
        kakaoIdentity("kakao-100", existing.getEmail(), true, true);

        KakaoCallbackResponse candidate = service.loginWithCode("oauth-code");
        String storedHash = jdbcTemplate.queryForObject(
            "select token_hash from kakao_account_link_attempts", String.class
        );
        assertThat(storedHash).isEqualTo(TokenHashUtil.sha256(candidate.linkAttemptToken()));
        assertThat(storedHash).isNotEqualTo(candidate.linkAttemptToken());
        assertThat(candidate.status()).isEqualTo("ACCOUNT_LINK_REQUIRED");
        assertThat(candidate.login()).isNull();
        assertThat(candidate.maskedEmail()).contains("***");
        assertThat(socialAccounts.count()).isZero();
        verify(jwtTokenProvider, never()).createToken(any(), anyString(), anyLong());

        service.sendAccountLinkCode(candidate.linkAttemptToken());
        String code = lastSentCode(1);
        assertThatThrownBy(() -> service.verifyAccountLinkCode(candidate.linkAttemptToken(), "000000"))
            .isInstanceOf(EmailVerificationException.class);
        EmailVerificationCode savedCode = codes.findAll().get(0);
        assertThat(savedCode.getAttemptCount()).isEqualTo(1);
        assertThat(socialAccounts.count()).isZero();

        service.verifyAccountLinkCode(candidate.linkAttemptToken(), code);
        assertThat(socialAccounts.count()).isZero();
        verify(jwtTokenProvider, never()).createToken(any(), anyString(), anyLong());

        assertThat(service.completeAccountLink(candidate.linkAttemptToken()).accessToken()).isEqualTo("test-jwt");
        verify(jwtTokenProvider).createToken(existing.getId(), existing.getEmail(), 1L);
        assertThat(socialAccounts.count()).isEqualTo(1);
        SocialAccount linked = socialAccounts.findAll().get(0);
        assertThat(linked.getUser().getId()).isEqualTo(existing.getId());
        assertThat(linked.getProviderUserId()).isEqualTo("kakao-100");
        assertThat(codes.findAll().get(0).isUsed()).isTrue();
        assertThatThrownBy(() -> service.completeAccountLink(candidate.linkAttemptToken()))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(socialAccounts.count()).isEqualTo(1);
    }

    @Test
    void expiredOrCancelledAttemptNeverLinksOrIssuesJwt() {
        users.saveAndFlush(new User("local@example.test", "hash", "Local", LoginType.LOCAL));
        kakaoIdentity("kakao-200", "local@example.test", true, true);
        KakaoCallbackResponse candidate = service.loginWithCode("oauth-code");

        assertThat(socialAccounts.count()).isZero();
        clock.advanceMinutes(11);
        assertThatThrownBy(() -> service.sendAccountLinkCode(candidate.linkAttemptToken()))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.completeAccountLink(candidate.linkAttemptToken()))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(socialAccounts.count()).isZero();
        verify(jwtTokenProvider, never()).createToken(any(), anyString(), anyLong());
    }

    @Test
    void codeFromAnotherAttemptCannotVerifyThisAttempt() {
        users.saveAndFlush(new User("first@example.test", "hash", "First", LoginType.LOCAL));
        users.saveAndFlush(new User("second@example.test", "hash", "Second", LoginType.LOCAL));
        kakaoIdentity("kakao-first", "first@example.test", true, true);
        String firstToken = service.loginWithCode("oauth-code").linkAttemptToken();
        service.sendAccountLinkCode(firstToken);
        String firstCode = lastSentCode(1);

        kakaoIdentity("kakao-second", "second@example.test", true, true);
        String secondToken = service.loginWithCode("oauth-code").linkAttemptToken();
        service.sendAccountLinkCode(secondToken);

        assertThatThrownBy(() -> service.verifyAccountLinkCode(secondToken, firstCode))
            .isInstanceOf(EmailVerificationException.class);
        assertThat(socialAccounts.count()).isZero();
        verify(jwtTokenProvider, never()).createToken(any(), anyString(), anyLong());
    }

    @Test
    void accountLinkCodeStopsAfterFiveWrongAttempts() {
        users.saveAndFlush(new User("local@example.test", "hash", "Local", LoginType.LOCAL));
        kakaoIdentity("kakao-limited", "local@example.test", true, true);
        String token = service.loginWithCode("oauth-code").linkAttemptToken();
        service.sendAccountLinkCode(token);
        String correctCode = lastSentCode(1);

        for (int attempt = 1; attempt <= 5; attempt++) {
            assertThatThrownBy(() -> service.verifyAccountLinkCode(token, "wrong-code"))
                .isInstanceOf(EmailVerificationException.class);
            assertThat(codes.findAll().get(0).getAttemptCount()).isEqualTo(attempt);
        }
        assertThatThrownBy(() -> service.verifyAccountLinkCode(token, correctCode))
            .isInstanceOf(EmailVerificationException.class)
            .hasMessageContaining("횟수");
        assertThat(socialAccounts.count()).isZero();
        verify(jwtTokenProvider, never()).createToken(any(), anyString(), anyLong());
    }

    @Test
    void invalidOrUnverifiedKakaoEmailNeverLinksExistingUser() {
        User existing = users.saveAndFlush(new User("local@example.test", "hash", "Local", LoginType.LOCAL));
        kakaoIdentity("kakao-unverified", existing.getEmail(), false, false);

        KakaoCallbackResponse response = service.loginWithCode("oauth-code");

        assertThat(response.status()).isEqualTo("AUTHENTICATED");
        assertThat(response.login().user().email()).isEqualTo("kakao-kakao-unverified@kakao.local");
        assertThat(socialAccounts.findAll().get(0).getUser().getId()).isNotEqualTo(existing.getId());
    }

    @Test
    void concurrentCompletionOfSameKakaoAccountCreatesOnlyOneSocialAccount() throws Exception {
        users.saveAndFlush(new User("local@example.test", "hash", "Local", LoginType.LOCAL));
        kakaoIdentity("kakao-concurrent", "local@example.test", true, true);
        String firstToken = service.loginWithCode("oauth-code").linkAttemptToken();
        service.sendAccountLinkCode(firstToken);
        service.verifyAccountLinkCode(firstToken, lastSentCode(1));

        clock.advanceMinutes(2);
        String secondToken = service.loginWithCode("oauth-code").linkAttemptToken();
        service.sendAccountLinkCode(secondToken);
        service.verifyAccountLinkCode(secondToken, lastSentCode(2));

        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> finishAfterLatch(start, firstToken));
            var second = executor.submit(() -> finishAfterLatch(start, secondToken));
            start.countDown();
            var results = java.util.List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(results).containsExactlyInAnyOrder("linked", "rejected");
            assertThat(socialAccounts.count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentCompletionOfSameLinkAttemptConsumesItOnlyOnce() throws Exception {
        users.saveAndFlush(new User("local@example.test", "hash", "Local", LoginType.LOCAL));
        kakaoIdentity("kakao-same-attempt", "local@example.test", true, true);
        String token = service.loginWithCode("oauth-code").linkAttemptToken();
        service.sendAccountLinkCode(token);
        service.verifyAccountLinkCode(token, lastSentCode(1));

        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> finishAfterLatch(start, token));
            var second = executor.submit(() -> finishAfterLatch(start, token));
            start.countDown();
            assertThat(java.util.List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder("linked", "rejected");
            assertThat(socialAccounts.count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    private String finishAfterLatch(CountDownLatch latch, String token) throws InterruptedException {
        latch.await();
        try {
            service.completeAccountLink(token);
            return "linked";
        } catch (IllegalArgumentException exception) {
            return "rejected";
        }
    }

    private void kakaoIdentity(String providerId, String email, boolean valid, boolean verified) {
        when(kakaoClient.requestUserInfo("test-kakao-token"))
            .thenReturn(new KakaoUserInfo(providerId, email, "Kakao", valid, verified));
    }

    private String lastSentCode(int expectedMessages) {
        ArgumentCaptor<EmailMessage> messages = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender, times(expectedMessages)).send(messages.capture());
        String body = messages.getAllValues().get(expectedMessages - 1).body();
        var matcher = Pattern.compile("\\b\\d{6}\\b").matcher(body);
        assertThat(matcher.find()).isTrue();
        return matcher.group();
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {User.class, SocialAccount.class, KakaoAccountLinkAttempt.class, EmailVerificationCode.class})
    @EnableJpaRepositories(basePackageClasses = {
        UserRepository.class, SocialAccountRepository.class,
        KakaoAccountLinkAttemptRepository.class, EmailVerificationCodeRepository.class
    })
    @Import({KakaoAuthService.class, EmailVerificationService.class, EmailVerificationCodeVerifier.class})
    static class TestApplication {
        @Bean MutableClock clock() { return new MutableClock(); }
        @Bean KakaoOAuthClient kakaoOAuthClient() { return mock(KakaoOAuthClient.class); }
        @Bean EmailSender emailSender() { return mock(EmailSender.class); }
        @Bean JwtTokenProvider jwtTokenProvider() { return mock(JwtTokenProvider.class); }
        @Bean AccountRejoinCooldownService cooldownService() { return mock(AccountRejoinCooldownService.class); }
        @Bean org.springframework.security.crypto.password.PasswordEncoder passwordEncoder() {
            var encoder = mock(org.springframework.security.crypto.password.PasswordEncoder.class);
            when(encoder.encode(anyString())).thenReturn("test-hash");
            return encoder;
        }
    }

    static class MutableClock extends Clock {
        private final AtomicReference<Instant> value = new AtomicReference<>(Instant.now());
        private final ZoneId zone = ZoneId.of("Asia/Seoul");
        void reset() { value.set(Instant.now()); }
        void advanceMinutes(long minutes) { value.updateAndGet(current -> current.plusSeconds(minutes * 60)); }
        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId requestedZone) { return Clock.fixed(instant(), requestedZone); }
        @Override public Instant instant() { return value.get(); }
    }
}
