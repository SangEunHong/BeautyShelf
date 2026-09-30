package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.audit.AdminAuditLogService;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.ratelimit.AuthRateLimiter;
import com.beautyshelf.auth.recovery.AuthRecoveryService;
import com.beautyshelf.auth.recovery.PasswordResetConfirmRequest;
import com.beautyshelf.auth.recovery.PasswordResetToken;
import com.beautyshelf.auth.recovery.PasswordResetTokenRepository;
import com.beautyshelf.auth.recovery.TokenHashUtil;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.common.error.GlobalExceptionHandler;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.security.CustomUserDetailsService;
import com.beautyshelf.security.JwtAccessDeniedHandler;
import com.beautyshelf.security.JwtAuthenticationEntryPoint;
import com.beautyshelf.security.JwtAuthenticationFilter;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.security.SecurityConfig;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.user.AdminUserService;
import com.beautyshelf.user.AdminUserStatusUpdateRequest;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.UpdatePasswordRequest;
import com.beautyshelf.user.UpdateUserProfileRequest;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserNotificationSetting;
import com.beautyshelf.user.UserNotificationSettingRepository;
import com.beautyshelf.user.UserProfileService;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Real transactions, independent connections, and deterministic stale-read interleavings. */
@SpringBootTest(classes = UserWriteConcurrencyIntegrationTest.TestApplication.class, properties = {
    "app.jwt.secret=test-only-user-write-secret-at-least-32-bytes",
    "app.jwt.expiration-millis=3600000",
    "spring.jpa.open-in-view=false"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class UserWriteConcurrencyIntegrationTest {
    @Autowired private UserRepository users;
    @Autowired private PasswordResetTokenRepository resetTokens;
    @Autowired private AuthService auth;
    @Autowired private UserProfileService profiles;
    @Autowired private AuthRecoveryService recovery;
    @Autowired private AdminUserService adminUsers;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;
    @MockBean private UserNotificationSettingRepository settings;
    @MockBean private SocialAccountRepository socialAccounts;
    @MockBean private KakaoChatbotUserRepository chatbotUsers;
    @MockBean private ProductRepository products;
    @MockBean private ProductUnitRepository units;
    @MockBean private AdminAuditLogService audit;
    private Long userId;
    private Long adminId;
    private String oldToken;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        boolean mysql = "true".equals(System.getenv("RUN_MYSQL_USER_WRITE_INTEGRATION"));
        if (mysql) {
            String url = required("USER_WRITE_INTEGRATION_DB_URL");
            if (!url.matches("^jdbc:mysql://(?:localhost|127\\.0\\.0\\.1):3306/beautyshelf_user_write_integration_[a-z0-9]+(?:\\?.*)?$")) {
                throw new IllegalStateException("User write tests require a dedicated local MySQL schema.");
            }
            properties.add("spring.datasource.url", () -> url);
            properties.add("spring.datasource.username", () -> required("USER_WRITE_INTEGRATION_DB_USERNAME"));
            properties.add("spring.datasource.password", () -> required("USER_WRITE_INTEGRATION_DB_PASSWORD"));
            properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
            properties.add("spring.flyway.enabled", () -> "true");
            properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        } else {
            properties.add("spring.datasource.url", () -> "jdbc:h2:mem:user_write_concurrency;MODE=MySQL;DB_CLOSE_DELAY=-1");
            properties.add("spring.datasource.username", () -> "sa");
            properties.add("spring.datasource.password", () -> "");
            properties.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
            properties.add("spring.flyway.enabled", () -> "false");
            properties.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalStateException(name + " is required.");
        return value;
    }

    @BeforeEach
    void prepare() {
        if ("true".equals(System.getenv("RUN_MYSQL_USER_WRITE_INTEGRATION"))) {
            assertThat(jdbc.queryForObject("select database()", String.class))
                .startsWith("beautyshelf_user_write_integration_");
        }
        resetTokens.deleteAll();
        users.deleteAll();
        when(settings.save(any(UserNotificationSetting.class))).thenAnswer(call -> call.getArgument(0));
        User user = users.saveAndFlush(new User("user-write@example.test", encoder.encode("old-password!"),
            "Original", LoginType.LOCAL));
        userId = user.getId();
        adminId = users.saveAndFlush(User.createAdmin("user-write-admin@example.test",
            encoder.encode("admin-password!"), "Test admin")).getId();
        oldToken = tokens.createToken(userId, user.getEmail(), user.getAuthVersion());
    }

    @Test
    void profileVsLogoutPreservesRevocationAndRejectsOldJwt() throws Exception {
        Throwable conflict = race(id -> profiles.updateProfile(id, new UpdateUserProfileRequest("Changed")),
            () -> auth.logout(userId));
        report("profile/logout", oldJwtStatus());
        assertThat(authVersion()).isEqualTo(1L);
        assertThat(oldJwtStatus()).isEqualTo(401);
        assertConflict(conflict);
    }

    @Test
    void profileVsPasswordChangeCannotRestoreOldPassword() throws Exception {
        Throwable conflict = race(id -> profiles.updateProfile(id, new UpdateUserProfileRequest("Changed")),
            () -> profiles.updatePassword(userId,
                new UpdatePasswordRequest("old-password!", "new-password!", "new-password!")));
        report("profile/password-change", oldJwtStatus());
        assertNewPasswordAndRevocation(conflict);
    }

    @Test
    void profileVsPasswordResetCannotRestoreOldPassword() throws Exception {
        User user = users.findById(userId).orElseThrow();
        String reset = "test-only-user-write-reset";
        resetTokens.saveAndFlush(new PasswordResetToken(user, TokenHashUtil.sha256(reset),
            LocalDateTime.now(ZoneId.of("Asia/Seoul")).plusMinutes(30)));
        Throwable conflict = race(id -> profiles.updateProfile(id, new UpdateUserProfileRequest("Changed")),
            () -> recovery.confirmPasswordReset(new PasswordResetConfirmRequest(
                reset, "new-password!", "new-password!")));
        report("profile/password-reset", oldJwtStatus());
        assertNewPasswordAndRevocation(conflict);
        assertThat(resetTokens.findByTokenHash(TokenHashUtil.sha256(reset)).orElseThrow().isUsed()).isTrue();
    }

    @Test
    void profileVsAdminSuspensionCannotRestoreActiveStatus() throws Exception {
        Throwable conflict = race(id -> profiles.updateProfile(id, new UpdateUserProfileRequest("Changed")),
            () -> adminUsers.updateStatus(adminId, userId,
                new AdminUserStatusUpdateRequest("SUSPENDED", "Test suspension")));
        report("profile/suspend", oldJwtStatus());
        assertThat(jdbc.queryForObject("select status from users where id = ?", String.class, userId))
            .isEqualTo("SUSPENDED");
        assertThat(oldJwtStatus()).isEqualTo(403);
        assertConflict(conflict);
    }

    @Test
    void termsVsLogoutCannotRestoreOldAuthVersion() throws Exception {
        Throwable conflict = race(id -> auth.agreeTerms(id, new TermsAgreementRequest(true, true, true)),
            () -> auth.logout(userId));
        report("terms/logout", oldJwtStatus());
        assertThat(authVersion()).isEqualTo(1L);
        assertThat(oldJwtStatus()).isEqualTo(401);
        assertConflict(conflict);
    }

    @Test
    void detachedUserMergeCannotUndoCommittedRevocation() {
        User stale = users.findById(userId).orElseThrow();
        auth.logout(userId);
        stale.updateNickname("Detached");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> users.saveAndFlush(stale))
            .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(authVersion()).isEqualTo(1L);
    }

    @Test
    void normalProfileAndTermsUpdatesStillCommit() {
        profiles.updateProfile(userId, new UpdateUserProfileRequest("Normal profile"));
        auth.agreeTerms(userId, new TermsAgreementRequest(true, true, true));
        User persisted = users.findById(userId).orElseThrow();
        assertThat(persisted.getNickname()).isEqualTo("Normal profile");
        assertThat(persisted.isTermsAgreed()).isTrue();
        assertThat(persisted.isPrivacyAgreed()).isTrue();
        assertThat(persisted.isMarketingAgreed()).isTrue();
        assertThat(authVersion()).isZero();
    }

    private void assertNewPasswordAndRevocation(Throwable conflict) throws Exception {
        String hash = jdbc.queryForObject("select password from users where id = ?", String.class, userId);
        assertThat(encoder.matches("new-password!", hash)).isTrue();
        assertThat(encoder.matches("old-password!", hash)).isFalse();
        assertThat(authVersion()).isEqualTo(1L);
        assertThat(oldJwtStatus()).isEqualTo(401);
        assertConflict(conflict);
        mvc.perform(post("/api/auth/login").contentType("application/json")
            .content("{\"email\":\"user-write@example.test\",\"password\":\"old-password!\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType("application/json")
            .content("{\"email\":\"user-write@example.test\",\"password\":\"new-password!\"}"))
            .andExpect(status().isOk());
    }

    private Throwable race(Consumer<Long> staleMutation, Runnable securityMutation) throws Exception {
        CountDownLatch loaded = new CountDownLatch(1);
        CountDownLatch committed = new CountDownLatch(1);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var stale = executor.submit(() -> {
                new TransactionTemplate(transactions).executeWithoutResult(tx -> {
                    // Cache the managed entity before B commits. The real service joins this transaction.
                    users.findById(userId).orElseThrow();
                    loaded.countDown();
                    try {
                        if (!committed.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Security transaction timeout");
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(exception);
                    }
                    staleMutation.accept(userId);
                    entityManager.flush();
                });
            });
            assertThat(loaded.await(10, TimeUnit.SECONDS)).isTrue();
            securityMutation.run(); // proxied @Transactional method returns only after commit
            committed.countDown();
            try {
                stale.get(15, TimeUnit.SECONDS);
                return null;
            } catch (ExecutionException exception) {
                return exception.getCause();
            }
        } finally {
            committed.countDown();
            executor.shutdownNow();
        }
    }

    private void assertConflict(Throwable conflict) {
        assertThat(conflict).isInstanceOfAny(OptimisticLockingFailureException.class, OptimisticLockException.class);
    }

    private long authVersion() {
        return jdbc.queryForObject("select auth_version from users where id = ?", Long.class, userId);
    }

    private int oldJwtStatus() throws Exception {
        return mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + oldToken))
            .andReturn().getResponse().getStatus();
    }

    private void report(String scenario, int jwtStatus) {
        String hash = jdbc.queryForObject("select password from users where id = ?", String.class, userId);
        String state = jdbc.queryForObject("select status from users where id = ?", String.class, userId);
        // Only synthetic test outcomes, never passwords, hashes, tokens, or personal data.
        System.out.printf("USER_WRITE_RACE %s: authVersion=%d, oldPasswordMatches=%s, status=%s, oldJwtHttp=%d%n",
            scenario, authVersion(), encoder.matches("old-password!", hash), state, jwtStatus);
    }

    @Configuration
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {User.class, PasswordResetToken.class})
    @EnableJpaRepositories(basePackageClasses = {UserRepository.class, PasswordResetTokenRepository.class})
    @Import({SecurityConfig.class, JwtTokenProvider.class, JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class, CustomUserDetailsService.class,
        AuthService.class, AuthController.class, UserProfileService.class, AuthRecoveryService.class,
        AdminUserService.class, GlobalExceptionHandler.class})
    static class TestApplication {
        @Bean EmailVerificationService emailVerificationService() { return mock(EmailVerificationService.class); }
        @Bean AuthRateLimiter authRateLimiter() { return mock(AuthRateLimiter.class); }
        @Bean AccountRejoinCooldownService cooldownService() { return mock(AccountRejoinCooldownService.class); }
        @Bean Clock clock() { return Clock.system(ZoneId.of("Asia/Seoul")); }
    }
}
