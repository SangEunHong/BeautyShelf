package com.beautyshelf.auth;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.auth.email.EmailVerificationResponse;
import com.beautyshelf.auth.email.EmailVerificationSendRequest;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.email.EmailVerificationVerifyRequest;
import com.beautyshelf.security.AuthenticatedUser;
import com.beautyshelf.user.UserResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;

    public AuthController(AuthService authService, EmailVerificationService emailVerificationService) {
        this.authService = authService;
        this.emailVerificationService = emailVerificationService;
    }

    @PostMapping("/signup")
    public ApiResponse<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ApiResponse.ok(authService.signup(request));
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/email-verification/send")
    public ApiResponse<EmailVerificationResponse> sendEmailVerification(
        @Valid @RequestBody EmailVerificationSendRequest request
    ) {
        return ApiResponse.ok(emailVerificationService.sendSignupCode(request));
    }

    @PostMapping("/email-verification/verify")
    public ApiResponse<EmailVerificationResponse> verifyEmailVerification(
        @Valid @RequestBody EmailVerificationVerifyRequest request
    ) {
        return ApiResponse.ok(emailVerificationService.verifySignupCode(request));
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return ApiResponse.ok(authService.getCurrentUser(principal.userId()));
    }

    @PostMapping("/me/terms-agreement")
    public ApiResponse<UserResponse> agreeTerms(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody TermsAgreementRequest request
    ) {
        return ApiResponse.ok(authService.agreeTerms(principal.userId(), request));
    }
}
