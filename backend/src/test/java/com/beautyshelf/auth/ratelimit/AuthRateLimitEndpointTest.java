package com.beautyshelf.auth.ratelimit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.auth.AuthController;
import com.beautyshelf.auth.AuthService;
import com.beautyshelf.auth.LoginResponse;
import com.beautyshelf.auth.email.EmailVerificationResponse;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.kakao.KakaoAuthController;
import com.beautyshelf.auth.kakao.KakaoAuthService;
import com.beautyshelf.auth.recovery.AuthRecoveryController;
import com.beautyshelf.auth.recovery.AuthRecoveryService;
import com.beautyshelf.auth.recovery.FindIdResponse;
import com.beautyshelf.common.error.GlobalExceptionHandler;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AuthRateLimitEndpointTest {
    private static final String LOGIN = "{\"email\":\"member@example.com\",\"password\":\"wrong-password\"}";
    private static final String MAIL = "{\"email\":\"member@example.com\"}";

    private final AtomicReference<Instant> instant = new AtomicReference<>(Instant.parse("2026-09-29T00:00:00Z"));
    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneId.of("Asia/Seoul"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return instant.get(); }
    };
    private final AuthService authService = mock(AuthService.class);
    private final EmailVerificationService emailService = mock(EmailVerificationService.class);
    private final AuthRecoveryService recoveryService = mock(AuthRecoveryService.class);
    private final KakaoAuthService kakaoService = mock(KakaoAuthService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AuthRateLimiter limiter = new AuthRateLimiter(properties(), clock);
        mockMvc = MockMvcBuilders.standaloneSetup(
            new AuthController(authService, emailService, limiter),
            new AuthRecoveryController(recoveryService, limiter),
            new KakaoAuthController(kakaoService, limiter)
        ).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void invalidLoginIsLimitedAndWindowRecovers() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("Invalid email or password."));

        login("127.0.0.1").andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
        login("127.0.0.1").andExpect(status().isUnauthorized());
        login("127.0.0.1").andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.error.code").value("AUTH_RATE_LIMIT_EXCEEDED"))
            .andExpect(header().exists("Retry-After"));
        instant.set(instant.get().plus(Duration.ofMinutes(15)));
        login("127.0.0.1").andExpect(status().isUnauthorized());
        verify(authService, org.mockito.Mockito.times(3)).login(any());
    }

    @Test
    void successfulLoginBelowLimitIsUnchanged() throws Exception {
        when(authService.login(any())).thenReturn(new LoginResponse("test-token", "Bearer", null));
        login("127.0.0.1").andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void oneIdentifierAcrossDifferentSourcesIsLimited() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("Invalid email or password."));

        login("127.0.0.1").andExpect(status().isUnauthorized());
        login("127.0.0.2").andExpect(status().isUnauthorized());
        login("127.0.0.3").andExpect(status().isTooManyRequests());
        verify(authService, org.mockito.Mockito.times(2)).login(any());
    }

    @Test
    void oneSourceAcrossDifferentIdentifiersIsLimitedDespiteForwardedFor() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("Invalid email or password."));

        loginAs("first@example.com", "1.1.1.1").andExpect(status().isUnauthorized());
        loginAs("second@example.com", "2.2.2.2").andExpect(status().isUnauthorized());
        loginAs("third@example.com", "3.3.3.3").andExpect(status().isTooManyRequests());
        verify(authService, org.mockito.Mockito.times(2)).login(any());
    }

    @Test
    void emailSendUsesSameIdentifierAcrossSourcesAndReturns429() throws Exception {
        when(recoveryService.sendPasswordResetCode(any()))
            .thenReturn(new EmailVerificationResponse(false, "requested"));
        emailSend("127.0.0.1", MAIL).andExpect(status().isOk());
        emailSend("127.0.0.2", MAIL).andExpect(status().isOk());
        emailSend("127.0.0.3", MAIL).andExpect(status().isTooManyRequests());
        verify(recoveryService, org.mockito.Mockito.times(2)).sendPasswordResetCode(any());
    }

    @Test
    void emailSendSourceLimitCannotBeBypassedByForwardedForOrDifferentEmails() throws Exception {
        when(emailService.sendSignupCode(any())).thenReturn(new EmailVerificationResponse(false, "requested"));
        signupEmailSend("first@example.com", "1.1.1.1").andExpect(status().isOk());
        signupEmailSend("second@example.com", "2.2.2.2").andExpect(status().isOk());
        signupEmailSend("third@example.com", "3.3.3.3").andExpect(status().isTooManyRequests());
        verify(emailService, org.mockito.Mockito.times(2)).sendSignupCode(any());
    }

    @Test
    void accountLinkMailOverLimitDoesNotReachKakaoService() throws Exception {
        String body = "{\"linkAttemptToken\":\"opaque-test-token\"}";
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/auth/kakao/account-link/code/send")
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/auth/kakao/account-link/code/send")
            .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isTooManyRequests());
        verify(kakaoService, org.mockito.Mockito.times(2)).sendAccountLinkCode("opaque-test-token");
    }

    @Test
    void findIdEnumerationIsLimitedBeforeRepositoryFacingService() throws Exception {
        when(recoveryService.findId(any())).thenReturn(new FindIdResponse(java.util.List.of(), "requested"));
        String body = "{\"name\":\"Public Name\",\"nickname\":\"public-nickname\"}";
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/auth/find-id").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/auth/find-id").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isTooManyRequests());
        verify(recoveryService, org.mockito.Mockito.times(2)).findId(any());
    }

    @Test
    void nicknameAvailabilityIsPublicButRateLimited() throws Exception {
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/auth/check-nickname").param("nickname", "public-nickname"))
                .andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/auth/check-nickname").param("nickname", "public-nickname"))
            .andExpect(status().isTooManyRequests());
        verify(authService, org.mockito.Mockito.times(2)).checkNickname("public-nickname");
    }

    @Test
    void emailLookupCodeSendIsRateLimitedBeforeMailService() throws Exception {
        String body = "{\"name\":\"Beauty\",\"nickname\":\"lookup-nickname\"}";
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/auth/find-id/code/send")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/auth/find-id/code/send")
            .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isTooManyRequests());
        verify(recoveryService, org.mockito.Mockito.times(2)).sendEmailLookupCode(any());
    }

    @Test
    void invalidSignupGenderIsRejectedBeforeSignupService() throws Exception {
        String body = "{\"email\":\"new@example.com\",\"password\":\"password!\","
            + "\"name\":\"Beauty\",\"gender\":\"OTHER\",\"nickname\":\"Beauty\","
            + "\"termsAgreed\":true,\"privacyAgreed\":true}";
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest());
        verify(authService, org.mockito.Mockito.never()).signup(any());
    }

    @Test
    void signupSourceIsLimitedBeforeSignupService() throws Exception {
        String body = "{\"email\":\"new@example.com\",\"password\":\"password!\","
            + "\"name\":\"New Name\",\"gender\":\"FEMALE\",\"nickname\":\"New\","
            + "\"termsAgreed\":true,\"privacyAgreed\":true}";
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isTooManyRequests());
        verify(authService, org.mockito.Mockito.times(2)).signup(any());
    }

    private org.springframework.test.web.servlet.ResultActions login(String remoteAddr) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
            .with(request -> { request.setRemoteAddr(remoteAddr); return request; })
            .contentType(MediaType.APPLICATION_JSON).content(LOGIN));
    }

    private org.springframework.test.web.servlet.ResultActions loginAs(String email, String forwardedFor) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
            .with(request -> { request.setRemoteAddr("127.0.0.1"); return request; })
            .header("X-Forwarded-For", forwardedFor)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"));
    }

    private org.springframework.test.web.servlet.ResultActions emailSend(String remoteAddr, String body) throws Exception {
        return mockMvc.perform(post("/api/auth/password-reset/code/send")
            .with(request -> { request.setRemoteAddr(remoteAddr); return request; })
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private org.springframework.test.web.servlet.ResultActions signupEmailSend(String email, String forwardedFor) throws Exception {
        return mockMvc.perform(post("/api/auth/email-verification/send")
            .with(request -> { request.setRemoteAddr("127.0.0.1"); return request; })
            .header("X-Forwarded-For", forwardedFor)
            .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email + "\"}"));
    }

    private AuthRateLimitProperties properties() {
        var small = new AuthRateLimitProperties.Policy(2, Duration.ofMinutes(15));
        var standard = new AuthRateLimitProperties.Policy(100, Duration.ofHours(1));
        return new AuthRateLimitProperties(
            small, small, small, standard, small, small,
            standard, standard, small, small, small, standard, standard, 10_000
        );
    }
}
