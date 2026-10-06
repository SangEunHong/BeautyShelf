package com.beautyshelf.auth.recovery;

import com.beautyshelf.auth.email.EmailVerificationResponse;
import com.beautyshelf.auth.email.EmailVerificationSendRequest;
import com.beautyshelf.auth.email.EmailVerificationVerifyRequest;
import com.beautyshelf.auth.ratelimit.AuthRateLimiter;
import com.beautyshelf.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth Recovery", description = "이메일 찾기와 비밀번호 재설정 API")
@RestController
@RequestMapping("/api/auth")
public class AuthRecoveryController {

    private final AuthRecoveryService authRecoveryService;
    private final AuthRateLimiter authRateLimiter;

    public AuthRecoveryController(AuthRecoveryService authRecoveryService, AuthRateLimiter authRateLimiter) {
        this.authRecoveryService = authRecoveryService;
        this.authRateLimiter = authRateLimiter;
    }

    @Operation(summary = "이메일 찾기", description = "이름과 닉네임으로 가입 이메일을 찾아 마스킹된 이메일을 반환합니다.")
    @PostMapping("/find-id")
    public ApiResponse<FindIdResponse> findId(@Valid @RequestBody FindIdRequest request, HttpServletRequest servletRequest) {
        authRateLimiter.findId(request.nickname(), servletRequest.getRemoteAddr());
        return ApiResponse.ok(authRecoveryService.findId(request));
    }

    @PostMapping("/find-id/code/send")
    public ApiResponse<EmailVerificationResponse> sendEmailLookupCode(
        @Valid @RequestBody FindIdRequest request, HttpServletRequest servletRequest
    ) {
        authRateLimiter.findId(request.nickname(), servletRequest.getRemoteAddr());
        authRateLimiter.emailSend(request.nickname(), "EMAIL_LOOKUP", servletRequest.getRemoteAddr());
        return ApiResponse.ok(authRecoveryService.sendEmailLookupCode(request));
    }

    @PostMapping("/find-id/code/verify")
    public ApiResponse<EmailLookupVerifiedResponse> verifyEmailLookupCode(
        @Valid @RequestBody EmailLookupVerifyRequest request, HttpServletRequest servletRequest
    ) {
        authRateLimiter.findId(request.nickname(), servletRequest.getRemoteAddr());
        authRateLimiter.verification(request.nickname(), servletRequest.getRemoteAddr());
        return ApiResponse.ok(authRecoveryService.verifyEmailLookupCode(request));
    }

    @Operation(summary = "비밀번호 재설정 인증번호 발송", description = "이메일 존재 여부를 노출하지 않고 인증번호 발송을 요청합니다.")
    @PostMapping("/password-reset/code/send")
    public ApiResponse<EmailVerificationResponse> sendPasswordResetCode(
        @Valid @RequestBody EmailVerificationSendRequest request,
        HttpServletRequest servletRequest
    ) {
        authRateLimiter.emailSend(request.email(), "PASSWORD_RESET", servletRequest.getRemoteAddr());
        return ApiResponse.ok(authRecoveryService.sendPasswordResetCode(request));
    }

    @Operation(summary = "비밀번호 재설정 인증번호 확인", description = "인증 성공 시 일회성 재설정 토큰을 한 번만 반환합니다.")
    @PostMapping("/password-reset/code/verify")
    public ApiResponse<PasswordResetCodeVerificationResponse> verifyPasswordResetCode(
        @Valid @RequestBody EmailVerificationVerifyRequest request,
        HttpServletRequest servletRequest
    ) {
        authRateLimiter.verification(request.email(), servletRequest.getRemoteAddr());
        return ApiResponse.ok(authRecoveryService.verifyPasswordResetCode(request));
    }

    @Operation(summary = "비밀번호 재설정 인증번호 발송 요청", description = "이전 클라이언트 호환성을 위한 인증번호 발송 요청입니다.")
    @PostMapping("/password-reset/request")
    public ApiResponse<PasswordResetResponse> requestPasswordReset(
        @Valid @RequestBody PasswordResetRequest request,
        HttpServletRequest servletRequest
    ) {
        authRateLimiter.emailSend(request.email(), "PASSWORD_RESET", servletRequest.getRemoteAddr());
        return ApiResponse.ok(authRecoveryService.requestPasswordReset(request));
    }

    @Operation(summary = "비밀번호 재설정", description = "인증 완료 후 발급된 일회성 토큰으로 비밀번호를 변경합니다.")
    @PostMapping("/password-reset/confirm")
    public ApiResponse<PasswordResetResponse> confirmPasswordReset(
        @Valid @RequestBody PasswordResetConfirmRequest request,
        HttpServletRequest servletRequest
    ) {
        authRateLimiter.recovery(servletRequest.getRemoteAddr());
        return ApiResponse.ok(authRecoveryService.confirmPasswordReset(request));
    }
}
