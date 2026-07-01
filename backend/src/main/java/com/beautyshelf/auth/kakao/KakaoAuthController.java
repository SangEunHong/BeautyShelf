package com.beautyshelf.auth.kakao;

import com.beautyshelf.auth.LoginResponse;
import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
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

    public KakaoAuthController(KakaoAuthService kakaoAuthService) {
        this.kakaoAuthService = kakaoAuthService;
    }

    @GetMapping("/login")
    public ApiResponse<KakaoLoginUrlResponse> login() {
        return ApiResponse.ok(kakaoAuthService.getLoginUrl());
    }

    @GetMapping("/callback")
    public ApiResponse<LoginResponse> callback(@RequestParam String code) {
        return ApiResponse.ok(kakaoAuthService.loginWithCode(code));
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
