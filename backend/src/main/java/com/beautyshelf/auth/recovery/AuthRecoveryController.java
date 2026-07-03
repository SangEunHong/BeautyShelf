package com.beautyshelf.auth.recovery;

import com.beautyshelf.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth Recovery", description = "아이디 찾기와 비밀번호 재설정 API")
@RestController
@RequestMapping("/api/auth")
public class AuthRecoveryController {

    private final AuthRecoveryService authRecoveryService;

    public AuthRecoveryController(AuthRecoveryService authRecoveryService) {
        this.authRecoveryService = authRecoveryService;
    }

    @Operation(summary = "아이디 찾기", description = "닉네임으로 가입 이메일을 찾아 마스킹된 이메일 목록을 반환합니다.")
    @PostMapping("/find-id")
    public ApiResponse<FindIdResponse> findId(@Valid @RequestBody FindIdRequest request) {
        return ApiResponse.ok(authRecoveryService.findId(request));
    }

    @Operation(summary = "비밀번호 재설정 요청", description = "가입 이메일로 비밀번호 재설정 토큰을 발급합니다. local/dev 환경에서만 devResetUrl을 반환합니다.")
    @PostMapping("/password-reset/request")
    public ApiResponse<PasswordResetResponse> requestPasswordReset(
        @Valid @RequestBody PasswordResetRequest request
    ) {
        return ApiResponse.ok(authRecoveryService.requestPasswordReset(request));
    }

    @Operation(summary = "비밀번호 재설정 실행", description = "유효한 재설정 토큰으로 비밀번호를 변경합니다.")
    @PostMapping("/password-reset/confirm")
    public ApiResponse<PasswordResetResponse> confirmPasswordReset(
        @Valid @RequestBody PasswordResetConfirmRequest request
    ) {
        return ApiResponse.ok(authRecoveryService.confirmPasswordReset(request));
    }
}
