package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.ratelimit.AuthRateLimiter;
import com.beautyshelf.auth.recovery.AuthRecoveryService;
import com.beautyshelf.auth.recovery.PasswordResetConfirmRequest;
import com.beautyshelf.auth.recovery.PasswordResetToken;
import com.beautyshelf.auth.recovery.PasswordResetTokenRepository;
import com.beautyshelf.auth.recovery.TokenHashUtil;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.security.CustomUserDetailsService;
import com.beautyshelf.security.JwtAccessDeniedHandler;
import com.beautyshelf.security.JwtAuthenticationEntryPoint;
import com.beautyshelf.security.JwtAuthenticationFilter;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.security.SecurityConfig;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.UpdatePasswordRequest;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserNotificationSettingRepository;
import com.beautyshelf.user.UserProfileService;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = JwtRevocationIntegrationTest.TestApplication.class, properties = {
    "spring.datasource.url=jdbc:h2:mem:jwt_revocation;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.jwt.secret=test-only-jwt-secret-at-least-32-bytes",
    "app.jwt.expiration-millis=3600000"
})
@AutoConfigureMockMvc
class JwtRevocationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository users;
    @Autowired private PasswordResetTokenRepository resetTokens;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthService authService;
    @Autowired private UserProfileService profileService;
    @Autowired private AuthRecoveryService recoveryService;
    @MockBean private UserNotificationSettingRepository notificationSettings;
    @MockBean private SocialAccountRepository socialAccounts;
    @MockBean private KakaoChatbotUserRepository chatbotUsers;

    @BeforeEach
    void setUp() {
        resetTokens.deleteAll();
        users.deleteAll();
        users.saveAndFlush(new User(
            "jwt@example.test", passwordEncoder.encode("password!"), "JWT tester", LoginType.LOCAL
        ));
    }

    @Test
    void logoutRevokesAllPreviouslyIssuedTokensAndNewLoginWorks() throws Exception {
        String tokenA = login();
        Thread.sleep(1100);
        String tokenB = login();
        assertThat(tokenA).isNotEqualTo(tokenB);
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + tokenA))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + tokenB))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/logout").header(AUTHORIZATION, "Bearer " + tokenA))
            .andExpect(status().isOk());

        User persisted = users.findByEmail("jwt@example.test").orElseThrow();
        assertThat(persisted.getAuthVersion()).isEqualTo(1L);
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + tokenA))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + tokenB))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
        mockMvc.perform(post("/api/auth/logout").header(AUTHORIZATION, "Bearer " + tokenA))
            .andExpect(status().isUnauthorized());

        String tokenC = login();
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + tokenC))
            .andExpect(status().isOk());
    }

    @Test
    void logoutRequiresBearerAndDoesNotChangeVersionWithoutIt() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
            .andExpect(status().isUnauthorized());
        assertThat(users.findByEmail("jwt@example.test").orElseThrow().getAuthVersion()).isZero();
    }

    @Test
    void concurrentRevocationsDoNotLoseAnIncrement() throws Exception {
        Long userId = users.findByEmail("jwt@example.test").orElseThrow().getId();
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> { start.await(); authService.logout(userId); return true; });
            var second = executor.submit(() -> { start.await(); authService.logout(userId); return true; });
            start.countDown();
            assertThat(first.get(15, TimeUnit.SECONDS)).isTrue();
            assertThat(second.get(15, TimeUnit.SECONDS)).isTrue();
            assertThat(users.findById(userId).orElseThrow().getAuthVersion()).isEqualTo(2L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void passwordChangeCommitsRevocationAndNewPasswordCanLogin() throws Exception {
        String oldToken = login();
        Long userId = users.findByEmail("jwt@example.test").orElseThrow().getId();

        profileService.updatePassword(userId,
            new UpdatePasswordRequest("password!", "new-password!", "new-password!"));

        assertThat(users.findById(userId).orElseThrow().getAuthVersion()).isEqualTo(1L);
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + oldToken))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
        mockMvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content("{\"email\":\"jwt@example.test\",\"password\":\"password!\"}"))
            .andExpect(status().isUnauthorized());
        String newToken = login("new-password!");
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + newToken))
            .andExpect(status().isOk());
    }

    @Test
    void passwordResetCommitsRevocationAndConsumesToken() throws Exception {
        String oldToken = login();
        User user = users.findByEmail("jwt@example.test").orElseThrow();
        String rawToken = "reset-only-test-token";
        resetTokens.saveAndFlush(new PasswordResetToken(
            user, TokenHashUtil.sha256(rawToken), LocalDateTime.now(ZoneId.of("Asia/Seoul")).plusMinutes(30)
        ));

        recoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest(rawToken, "reset-password!", "reset-password!"));

        assertThat(users.findById(user.getId()).orElseThrow().getAuthVersion()).isEqualTo(1L);
        assertThat(resetTokens.findByTokenHash(TokenHashUtil.sha256(rawToken)).orElseThrow().isUsed()).isTrue();
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + oldToken))
            .andExpect(status().isUnauthorized());
        String newToken = login("reset-password!");
        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + newToken))
            .andExpect(status().isOk());
    }

    @Test
    void suspendedUserIsBlockedWithAlreadyIssuedJwt() throws Exception {
        String token = login();
        User user = users.findByEmail("jwt@example.test").orElseThrow();
        user.suspend("test suspension");
        users.saveAndFlush(user);

        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("ACCOUNT_SUSPENDED"));
    }

    @Test
    void deletedUserCannotUsePreviouslyIssuedJwt() throws Exception {
        String token = login();
        users.deleteAll();

        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isUnauthorized());
    }


    private String login() throws Exception {
        return login("password!");
    }

    private String login(String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content("{\"email\":\"jwt@example.test\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(body);
        return json.at("/data/accessToken").asText();
    }

    @Configuration
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {User.class, PasswordResetToken.class})
    @EnableJpaRepositories(basePackageClasses = {UserRepository.class, PasswordResetTokenRepository.class})
    @Import({
        SecurityConfig.class, JwtTokenProvider.class, JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
        CustomUserDetailsService.class, AuthService.class, AuthController.class,
        UserProfileService.class, AuthRecoveryService.class
    })
    static class TestApplication {
        @Bean EmailVerificationService emailVerificationService() { return mock(EmailVerificationService.class); }
        @Bean AuthRateLimiter authRateLimiter() { return mock(AuthRateLimiter.class); }
        @Bean AccountRejoinCooldownService cooldownService() { return mock(AccountRejoinCooldownService.class); }
        @Bean Clock clock() { return Clock.system(ZoneId.of("Asia/Seoul")); }
    }
}
