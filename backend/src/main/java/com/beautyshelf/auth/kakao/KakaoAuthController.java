package com.beautyshelf.auth.kakao;

import com.beautyshelf.auth.LoginResponse;
import com.beautyshelf.auth.email.EmailVerificationResponse;
import com.beautyshelf.auth.ratelimit.AuthRateLimiter;
import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/kakao")
public class KakaoAuthController {

    private final KakaoAuthService kakaoAuthService;
    private final AuthRateLimiter authRateLimiter;

    public KakaoAuthController(KakaoAuthService kakaoAuthService, AuthRateLimiter authRateLimiter) {
        this.kakaoAuthService = kakaoAuthService;
        this.authRateLimiter = authRateLimiter;
    }

    @GetMapping("/login")
    public ApiResponse<KakaoLoginUrlResponse> login(HttpServletRequest servletRequest) {
        authRateLimiter.kakao(servletRequest.getRemoteAddr());
        return ApiResponse.ok(kakaoAuthService.getLoginUrl());
    }

    @GetMapping("/callback")
    public ApiResponse<KakaoCallbackResponse> callback(@RequestParam String code, HttpServletRequest servletRequest) {
        authRateLimiter.kakao(servletRequest.getRemoteAddr());
        return ApiResponse.ok(kakaoAuthService.loginWithCode(code));
    }

    @PostMapping("/account-link/code/send")
    public ApiResponse<EmailVerificationResponse> sendAccountLinkCode(
        @Valid @RequestBody KakaoAccountLinkRequest request,
        HttpServletRequest servletRequest
    ) {
        authRateLimiter.accountLinkSend(request.linkAttemptToken(), servletRequest.getRemoteAddr());
        return ApiResponse.ok(kakaoAuthService.sendAccountLinkCode(request.linkAttemptToken()));
    }

    @PostMapping("/account-link/code/verify")
    public ApiResponse<EmailVerificationResponse> verifyAccountLinkCode(
        @Valid @RequestBody KakaoAccountLinkVerifyRequest request,
        HttpServletRequest servletRequest
    ) {
        authRateLimiter.accountLinkVerification(request.linkAttemptToken(), servletRequest.getRemoteAddr());
        return ApiResponse.ok(kakaoAuthService.verifyAccountLinkCode(request.linkAttemptToken(), request.code()));
    }

    @PostMapping("/account-link/complete")
    public ApiResponse<LoginResponse> completeAccountLink(@Valid @RequestBody KakaoAccountLinkRequest request, HttpServletRequest servletRequest) {
        authRateLimiter.recovery(servletRequest.getRemoteAddr());
        return ApiResponse.ok(kakaoAuthService.completeAccountLink(request.linkAttemptToken()));
    }

    @PostMapping("/link")
    public ApiResponse<KakaoStatusResponse> link(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody KakaoLinkRequest request
    ) {
        return ApiResponse.ok(kakaoAuthService.link(principal.userId(), request.code()));
    }

    @PostMapping("/unlink")
    public ApiResponse<Void> unlink(@AuthenticationPrincipal AuthenticatedUser principal) {
        kakaoAuthService.unlink(principal.userId());
        return ApiResponse.ok(null);
    }

    @GetMapping("/status")
    public ApiResponse<KakaoStatusResponse> status(@AuthenticationPrincipal AuthenticatedUser principal) {
        return ApiResponse.ok(kakaoAuthService.getStatus(principal.userId()));
    }
}
