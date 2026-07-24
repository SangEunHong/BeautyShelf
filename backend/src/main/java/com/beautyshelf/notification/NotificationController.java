package com.beautyshelf.notification;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<List<NotificationResponse>> getNotifications(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(notificationService.getNotifications(principal.userId()));
    }

    @PatchMapping("/{notificationId}/read")
    public ApiResponse<NotificationResponse> markAsRead(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long notificationId
    ) {
        return ApiResponse.ok(notificationService.markAsRead(principal.userId(), notificationId));
    }

    @PatchMapping("/{notificationId}/usage-deadline")
    public ApiResponse<NotificationResponse> decideUsageDeadline(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long notificationId,
        @Valid @RequestBody UsageDeadlineDecisionRequest request
    ) {
        return ApiResponse.ok(notificationService.decideUsageDeadline(
            principal.userId(), notificationId, request.policy()
        ));
    }

    @PatchMapping("/read-all")
    public ApiResponse<Void> markAllAsRead(@AuthenticationPrincipal AuthenticatedUser principal) {
        notificationService.markAllAsRead(principal.userId());
        return ApiResponse.ok(null);
    }
}
