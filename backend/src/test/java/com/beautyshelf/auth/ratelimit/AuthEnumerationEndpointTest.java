package com.beautyshelf.auth.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.beautyshelf.auth.AuthController;
import com.beautyshelf.auth.AuthService;
import com.beautyshelf.auth.email.EmailSender;
import com.beautyshelf.auth.email.EmailVerificationCodeRepository;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.recovery.AuthRecoveryController;
import com.beautyshelf.auth.recovery.AuthRecoveryService;
import com.beautyshelf.auth.recovery.PasswordResetTokenRepository;
import com.beautyshelf.common.error.GlobalExceptionHandler;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AuthEnumerationEndpointTest {
    private final UserRepository users = mock(UserRepository.class);
    private final EmailVerificationCodeRepository codes = mock(EmailVerificationCodeRepository.class);
    private final EmailSender sender = mock(EmailSender.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-09-29T00:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        when(passwords.encode(any())).thenReturn("dummy-hash");
        User existing = new User("member@example.com", "stored-hash", "member", LoginType.LOCAL);
        when(users.findByEmail("member@example.com")).thenReturn(Optional.of(existing));
        when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        var cooldown = mock(AccountRejoinCooldownService.class);
        var emailService = new EmailVerificationService(codes, users, sender, cooldown, clock, 5, 60, 5, 30);
        var authService = new AuthService(users, passwords, mock(JwtTokenProvider.class), emailService, cooldown);
        var recoveryService = new AuthRecoveryService(
            users, mock(PasswordResetTokenRepository.class), emailService, passwords, clock
        );
        var standard = new AuthRateLimitProperties.Policy(100, Duration.ofHours(1));
        var limiter = new AuthRateLimiter(new AuthRateLimitProperties(
            standard, standard, standard, standard, standard, standard,
            standard, standard, standard, standard, standard, standard, standard, 10_000
        ), clock);
        mockMvc = MockMvcBuilders.standaloneSetup(
            new AuthController(authService, emailService, limiter),
            new AuthRecoveryController(recoveryService, limiter)
        ).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void passwordResetExistingAndMissingEmailsHaveSameExternalResponse() throws Exception {
        var existing = request("/api/auth/password-reset/code/send", "member@example.com");
        var missing = request("/api/auth/password-reset/code/send", "missing@example.com");
        JsonNode existingBody = objectMapper.readTree(existing.getContentAsString());
        JsonNode missingBody = objectMapper.readTree(missing.getContentAsString());

        assertThat(existing.getStatus()).isEqualTo(200);
        assertThat(missing.getStatus()).isEqualTo(200);
        assertThat(existingBody.path("data")).isEqualTo(missingBody.path("data"));
        assertThat(existingBody.path("error")).isEqualTo(missingBody.path("error"));
        verify(sender, times(1)).send(any());
    }

    @Test
    void unknownAndWrongPasswordHaveSameExternalError() throws Exception {
        var unknown = request("/api/auth/login", "missing@example.com");
        var wrong = request("/api/auth/login", "member@example.com");
        JsonNode unknownBody = objectMapper.readTree(unknown.getContentAsString());
        JsonNode wrongBody = objectMapper.readTree(wrong.getContentAsString());

        assertThat(unknown.getStatus()).isEqualTo(401);
        assertThat(wrong.getStatus()).isEqualTo(401);
        assertThat(unknownBody.path("error")).isEqualTo(wrongBody.path("error"));
        verify(passwords).matches("wrong-password", "dummy-hash");
        verify(passwords).matches("wrong-password", "stored-hash");
    }

    private org.springframework.mock.web.MockHttpServletResponse request(String path, String email) throws Exception {
        String body = path.endsWith("/login")
            ? "{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"
            : "{\"email\":\"" + email + "\"}";
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
            .andReturn().getResponse();
    }
}
