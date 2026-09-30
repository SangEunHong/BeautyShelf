package com.beautyshelf.user;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import com.beautyshelf.withdrawal.WithdrawalRequest;
import com.beautyshelf.withdrawal.WithdrawalCoordinator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;

@Tag(name = "User Profile", description = "로그인 사용자 마이페이지 API")
@RestController
@RequestMapping("/api/users/me")
public class UserProfileController {

    private final UserProfileService userProfileService;
    private final WithdrawalCoordinator withdrawalCoordinator;

    public UserProfileController(UserProfileService userProfileService, WithdrawalCoordinator withdrawalCoordinator) {
        this.userProfileService = userProfileService;
        this.withdrawalCoordinator = withdrawalCoordinator;
    }

    @Operation(summary = "마이페이지 조회", description = "로그인한 사용자의 기본 정보, 알림 설정, 카카오 연결 상태를 조회합니다.")
    @GetMapping("/profile")
    public ApiResponse<UserProfileResponse> getProfile(@AuthenticationPrincipal AuthenticatedUser principal) {
        return ApiResponse.ok(userProfileService.getProfile(principal.userId()));
    }

    @Operation(summary = "마이페이지 기본 정보 수정", description = "로그인한 사용자의 닉네임을 수정합니다. 이메일과 비밀번호는 수정하지 않습니다.")
    @PatchMapping("/profile")
    public ApiResponse<UserProfileResponse> updateProfile(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody UpdateUserProfileRequest request
    ) {
        return ApiResponse.ok(userProfileService.updateProfile(principal.userId(), request));
    }

    @Operation(summary = "Verify current password", description = "Verifies the current password for the authenticated local account.")
    @PostMapping("/password/verify")
    public ApiResponse<VerifyCurrentPasswordResponse> verifyCurrentPassword(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody VerifyCurrentPasswordRequest request
    ) {
        return ApiResponse.ok(userProfileService.verifyCurrentPassword(principal.userId(), request));
    }

    @Operation(summary = "Change password", description = "Changes the password for the authenticated local account after verifying the current password.")
    @PatchMapping("/password")
    public ApiResponse<Void> updatePassword(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody UpdatePasswordRequest request
    ) {
        userProfileService.updatePassword(principal.userId(), request);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "Withdraw account", description = "Permanently removes the authenticated account and its user-created data.")
    @PostMapping("/withdrawal")
    public ResponseEntity<Void> withdraw(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody WithdrawalRequest request
    ) {
        withdrawalCoordinator.withdraw(principal.userId(), request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "알림 설정 조회", description = "로그인한 사용자의 알림 설정을 조회합니다. 설정이 없으면 기본값으로 생성합니다.")
    @GetMapping("/notification-settings")
    public ApiResponse<NotificationSettingResponse> getNotificationSetting(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(userProfileService.getNotificationSetting(principal.userId()));
    }

    @Operation(summary = "알림 설정 수정", description = "로그인한 사용자의 고정 기한 알림 설정을 수정합니다.")
    @PatchMapping("/notification-settings")
    public ApiResponse<NotificationSettingResponse> updateNotificationSetting(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody UpdateNotificationSettingRequest request
    ) {
        return ApiResponse.ok(userProfileService.updateNotificationSetting(principal.userId(), request));
    }
}
