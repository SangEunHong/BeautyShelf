package com.beautyshelf.user;

import com.beautyshelf.common.api.AdminPageResponse;
import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ApiResponse<AdminPageResponse<AdminUserSummaryResponse>> getUsers(
        @RequestParam(required = false) String query,
        @RequestParam(required = false) String loginType,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "createdAt,desc") String sort
    ) {
        return ApiResponse.ok(adminUserService.getUsers(query, loginType, status, page, size, sort));
    }

    @GetMapping("/{userId}")
    public ApiResponse<AdminUserDetailResponse> getUser(@PathVariable Long userId) {
        return ApiResponse.ok(adminUserService.getUser(userId));
    }

    @PatchMapping("/{userId}/status")
    public ApiResponse<AdminUserStatusResponse> updateStatus(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long userId,
        @RequestBody AdminUserStatusUpdateRequest request
    ) {
        return ApiResponse.ok(adminUserService.updateStatus(principal.userId(), userId, request));
    }
}
