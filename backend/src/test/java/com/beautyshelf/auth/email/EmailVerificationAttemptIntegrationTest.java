package com.beautyshelf.auth.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.recovery.TokenHashUtil;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.TimeZone;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(classes = EmailVerificationAttemptIntegrationTest.TestApplication.class, properties = {
    "spring.datasource.url=jdbc:h2:mem:email_verification_attempt;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EmailVerificationAttemptIntegrationTest {

    @DynamicPropertySource
    static void configureOptionalMySql(DynamicPropertyRegistry registry) {
        if (!"true".equalsIgnoreCase(System.getenv("RUN_MYSQL_AUTH_INTEGRATION"))) {
            return;
        }
        String url = requiredEnvironment("EMAIL_VERIFICATION_INTEGRATION_DB_URL");
        if (!url.matches("^jdbc:mysql://(?:localhost|127\\.0\\.0\\.1):3306/beautyshelf_email_verification_integration_[a-z0-9]+(?:\\?.*)?$")) {
            throw new IllegalStateException("Email verification integration must use a dedicated local MySQL database.");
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

    private static final String EMAIL = "attempt-test@example.com";
    private static final String CODE = "123456";

    @Autowired private EmailVerificationCodeRepository repository;
    @Autowired private EmailVerificationService service;
    @Autowired private TransactionTemplate transactions;
    @Autowired private EntityManager entityManager;
    @Autowired private MutableClock clock;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailSender emailSender;

    @BeforeEach
    void reset() {
        repository.deleteAll();
        org.mockito.Mockito.reset(userRepository);
        org.mockito.Mockito.reset(emailSender);
        clock.reset();
    }

    @Test
    void wrongCodePersistsAttemptAfterExceptionInFreshTransaction() {
        saveCode(EMAIL, EmailVerificationPurpose.SIGNUP);

        assertThatThrownBy(() -> service.verifySignupCode(new EmailVerificationVerifyRequest(EMAIL, "000000")))
            .isInstanceOf(IllegalArgumentException.class);

        assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isEqualTo(1);
    }

    @Test
    void emailLookupUsesSeparatePurposeAndPersistsFiveFailures() {
        saveCode(EMAIL, EmailVerificationPurpose.EMAIL_LOOKUP);
        for (int count = 1; count <= 5; count++) {
            assertThatThrownBy(() -> service.verifyEmailLookupCode(EMAIL, "000000"))
                .isInstanceOf(IllegalArgumentException.class);
            assertThat(attempts(EMAIL, EmailVerificationPurpose.EMAIL_LOOKUP)).isEqualTo(count);
        }
        assertThatThrownBy(() -> service.verifyEmailLookupCode(EMAIL, CODE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("확인 횟수를 초과");
    }

    @Test
    void signupCodeCannotVerifyEmailLookupPurpose() {
        saveCode(EMAIL, EmailVerificationPurpose.SIGNUP);
        assertThatThrownBy(() -> service.verifyEmailLookupCode(EMAIL, CODE))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void emailLookupCodeIsSingleUseAndExpiresAtExistingFiveMinuteBoundary() {
        saveCode(EMAIL, EmailVerificationPurpose.EMAIL_LOOKUP);
        Long codeId = service.verifyEmailLookupCode(EMAIL, CODE).getId();
        service.consumeEmailLookupVerification(EMAIL, codeId);
        assertThatThrownBy(() -> service.verifyEmailLookupCode(EMAIL, CODE))
            .isInstanceOf(IllegalArgumentException.class);

        repository.deleteAll();
        saveCode(EMAIL, EmailVerificationPurpose.EMAIL_LOOKUP);
        clock.advanceSeconds(301);
        assertThatThrownBy(() -> service.verifyEmailLookupCode(EMAIL, CODE))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("만료");
    }

    @Test
    void emailLookupResendKeepsExistingCooldown() {
        service.sendEmailLookupCode(EMAIL);
        assertThatThrownBy(() -> service.sendEmailLookupCode(EMAIL))
            .isInstanceOf(EmailVerificationException.class)
            .hasMessageContaining("다시 인증번호");
        assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.EMAIL_LOOKUP))
            .hasSize(1);
    }

    @Test
    void consecutiveFailuresReachConfiguredLimitAndBlockEvenCorrectCode() {
        saveCode(EMAIL, EmailVerificationPurpose.SIGNUP);
        for (int count = 1; count <= 5; count++) {
            assertThatThrownBy(() -> service.verifySignupCode(request(EMAIL, "000000")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("인증번호가 올바르지 않습니다.");
            assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isEqualTo(count);
        }

        assertThatThrownBy(() -> service.verifySignupCode(request(EMAIL, CODE)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("확인 횟수를 초과");
        assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isEqualTo(5);
    }

    @Test
    void correctCodeAndCorrectCodeAfterOneFailureStillVerify() {
        saveCode(EMAIL, EmailVerificationPurpose.SIGNUP);
        assertThat(service.verifySignupCode(request(EMAIL, CODE)).verified()).isTrue();
        Boolean verified = transactions.execute(status -> latest(EMAIL, EmailVerificationPurpose.SIGNUP).isVerified());
        assertThat(verified).isTrue();

        String secondEmail = "attempt-second@example.com";
        saveCode(secondEmail, EmailVerificationPurpose.SIGNUP);
        assertThatThrownBy(() -> service.verifySignupCode(request(secondEmail, "000000")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.verifySignupCode(request(secondEmail, CODE)).verified()).isTrue();
        assertThat(attempts(secondEmail, EmailVerificationPurpose.SIGNUP)).isEqualTo(1);
    }

    @Test
    void expiredCodeKeepsExistingNoAttemptPolicy() {
        repository.saveAndFlush(new EmailVerificationCode(
            EMAIL, TokenHashUtil.sha256(CODE), EmailVerificationPurpose.SIGNUP, LocalDateTime.now(clock),
            LocalDateTime.now(clock).minusSeconds(1)
        ));

        assertThatThrownBy(() -> service.verifySignupCode(request(EMAIL, "000000")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("만료");
        assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isZero();
    }

    @Test
    void resendCreatesNewCodeWithFreshAttemptCount() {
        service.sendSignupCode(new EmailVerificationSendRequest(EMAIL));
        assertThatThrownBy(() -> service.verifySignupCode(request(EMAIL, "not-the-code")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isEqualTo(1);

        clock.advanceSeconds(61);
        service.sendSignupCode(new EmailVerificationSendRequest(EMAIL));
        assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.SIGNUP))
            .hasSize(2);
        assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isZero();
    }

    @Test
    void immediateResendIsBlockedEvenWhenJvmDefaultTimeZoneIsUtc() {
        TimeZone originalTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            service.sendSignupCode(new EmailVerificationSendRequest(EMAIL));
            LocalDateTime savedCreatedAt = transactions.execute(
                status -> latest(EMAIL, EmailVerificationPurpose.SIGNUP).getCreatedAt()
            );
            assertThat(savedCreatedAt)
                .isEqualTo(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

            assertThatThrownBy(() -> service.sendSignupCode(new EmailVerificationSendRequest(EMAIL)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60초");
            assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.SIGNUP))
                .hasSize(1);
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void immediateResendIsBlockedWhenJvmDefaultTimeZoneIsSeoul() {
        TimeZone originalTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
            service.sendSignupCode(new EmailVerificationSendRequest(EMAIL));

            assertThatThrownBy(() -> service.sendSignupCode(new EmailVerificationSendRequest(EMAIL)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60초");
            assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.SIGNUP))
                .hasSize(1);
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void resendIsBlockedAtFiftyNineSecondsAndAllowedAtSixtySeconds() {
        service.sendSignupCode(new EmailVerificationSendRequest(EMAIL));
        clock.advanceSeconds(59);

        assertThatThrownBy(() -> service.sendSignupCode(new EmailVerificationSendRequest(EMAIL)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("60초");

        clock.advanceSeconds(1);
        service.sendSignupCode(new EmailVerificationSendRequest(EMAIL));
        assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.SIGNUP))
            .hasSize(2);
        assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isZero();
    }

    @Test
    void fiveFailedAttemptsCannotBeResetByImmediateResendUnderUtcJvm() {
        TimeZone originalTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            service.sendSignupCode(new EmailVerificationSendRequest(EMAIL));
            for (int attempt = 0; attempt < 5; attempt++) {
                assertThatThrownBy(() -> service.verifySignupCode(request(EMAIL, "not-the-code")))
                    .isInstanceOf(IllegalArgumentException.class);
            }
            assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isEqualTo(5);

            assertThatThrownBy(() -> service.sendSignupCode(new EmailVerificationSendRequest(EMAIL)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60초");
            assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.SIGNUP))
                .hasSize(1);
            assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isEqualTo(5);
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void accountLinkCannotResetFiveAttemptsByImmediateResendUnderUtcJvm() {
        TimeZone originalTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            Long codeId = service.sendAccountLinkCode(EMAIL);
            for (int attempt = 0; attempt < 5; attempt++) {
                assertThatThrownBy(() -> service.verifyAccountLinkCode(EMAIL, codeId, "not-the-code"))
                    .isInstanceOf(EmailVerificationException.class);
            }
            assertThat(attempts(EMAIL, EmailVerificationPurpose.ACCOUNT_LINK)).isEqualTo(5);

            assertThatThrownBy(() -> service.sendAccountLinkCode(EMAIL))
                .isInstanceOf(EmailVerificationException.class)
                .hasMessageContaining("잠시 후");
            assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.ACCOUNT_LINK))
                .hasSize(1);
            assertThat(attempts(EMAIL, EmailVerificationPurpose.ACCOUNT_LINK)).isEqualTo(5);
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void passwordResetResendUsesTheSameClockUnderUtcJvm() {
        TimeZone originalTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(new User(EMAIL, "encoded-password", "Tester", LoginType.LOCAL)));
            var first = service.sendPasswordResetCode(new EmailVerificationSendRequest(EMAIL));

            assertThat(service.sendPasswordResetCode(new EmailVerificationSendRequest(EMAIL))).isEqualTo(first);
            assertThat(repository.findAllByEmailAndPurposeAndUsedFalse(EMAIL, EmailVerificationPurpose.PASSWORD_RESET))
                .hasSize(1);
            org.mockito.Mockito.verify(emailSender, org.mockito.Mockito.times(1)).send(org.mockito.ArgumentMatchers.any());
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void passwordResetFailureCommitsEvenWhenCallingTransactionRollsBack() {
        saveCode(EMAIL, EmailVerificationPurpose.PASSWORD_RESET);

        assertThatThrownBy(() -> transactions.execute(status -> {
            service.verifyPasswordResetCode(request(EMAIL, "000000"));
            return null;
        })).isInstanceOfSatisfying(EmailVerificationException.class, exception ->
            assertThat(exception.getCode()).isEqualTo("PASSWORD_RESET_CODE_INVALID")
        );
        assertThat(attempts(EMAIL, EmailVerificationPurpose.PASSWORD_RESET)).isEqualTo(1);
    }

    @Test
    void passwordResetCorrectCodeStillMarksVerificationSuccessful() {
        saveCode(EMAIL, EmailVerificationPurpose.PASSWORD_RESET);

        assertThat(service.verifyPasswordResetCode(request(EMAIL, CODE)).isVerified()).isTrue();
        Boolean verified = transactions.execute(status -> latest(EMAIL, EmailVerificationPurpose.PASSWORD_RESET).isVerified());
        assertThat(verified).isTrue();
    }

    @Test
    void concurrentFailuresDoNotLoseIncrementsOrExceedLimit() throws Exception {
        saveCode(EMAIL, EmailVerificationPurpose.SIGNUP);
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(6);
        try {
            var tasks = IntStream.range(0, 6)
                .mapToObj(index -> executor.submit(() -> {
                    start.await();
                    try {
                        service.verifySignupCode(request(EMAIL, "000000"));
                        return "verified";
                    } catch (IllegalArgumentException exception) {
                        return exception.getMessage();
                    }
                }))
                .toList();
            start.countDown();
            var outcomes = tasks.stream().map(task -> {
                try {
                    return task.get(20, TimeUnit.SECONDS);
                } catch (Exception exception) {
                    throw new AssertionError(exception);
                }
            }).toList();

            assertThat(outcomes).filteredOn("인증번호가 올바르지 않습니다."::equals).hasSize(5);
            assertThat(outcomes).filteredOn(value -> value.contains("확인 횟수를 초과")).hasSize(1);
            assertThat(attempts(EMAIL, EmailVerificationPurpose.SIGNUP)).isEqualTo(5);
        } finally {
            executor.shutdownNow();
        }
    }

    private void saveCode(String email, EmailVerificationPurpose purpose) {
        repository.saveAndFlush(new EmailVerificationCode(
            email, TokenHashUtil.sha256(CODE), purpose, LocalDateTime.now(clock), LocalDateTime.now(clock).plusMinutes(5)
        ));
    }

    private EmailVerificationVerifyRequest request(String email, String code) {
        return new EmailVerificationVerifyRequest(email, code);
    }

    private int attempts(String email, EmailVerificationPurpose purpose) {
        return transactions.execute(status -> {
            entityManager.clear();
            return latest(email, purpose).getAttemptCount();
        });
    }

    private EmailVerificationCode latest(String email, EmailVerificationPurpose purpose) {
        return repository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose).orElseThrow();
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = EmailVerificationCode.class)
    @EnableJpaRepositories(basePackageClasses = EmailVerificationCodeRepository.class)
    @Import({EmailVerificationService.class, EmailVerificationCodeVerifier.class})
    static class TestApplication {
        @Bean MutableClock clock() {
            return new MutableClock();
        }

        @Bean UserRepository userRepository() {
            return mock(UserRepository.class);
        }

        @Bean EmailSender emailSender() {
            return mock(EmailSender.class);
        }

        @Bean AccountRejoinCooldownService cooldownService() {
            return mock(AccountRejoinCooldownService.class);
        }
    }

    static class MutableClock extends Clock {
        private final AtomicReference<Instant> instant = new AtomicReference<>(Instant.now());
        private final ZoneId zone = ZoneId.of("Asia/Seoul");

        void reset() {
            instant.set(Instant.now());
        }

        void advanceSeconds(long seconds) {
            instant.updateAndGet(current -> current.plusSeconds(seconds));
        }

        @Override public ZoneId getZone() {
            return zone;
        }

        @Override public Clock withZone(ZoneId requestedZone) {
            return Clock.fixed(instant(), requestedZone);
        }

        @Override public Instant instant() {
            return instant.get();
        }
    }
}
