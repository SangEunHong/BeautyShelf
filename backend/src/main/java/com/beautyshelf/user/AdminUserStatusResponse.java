package com.beautyshelf.user;

import java.time.LocalDateTime;

public record AdminUserStatusResponse(
    Long id,
    UserStatus status,
    LocalDateTime statusChangedAt,
    String statusReason
) {

    static AdminUserStatusResponse from(User user) {
        return new AdminUserStatusResponse(
            user.getId(),
            user.getStatus(),
            user.getStatusChangedAt(),
            user.getStatusReason()
        );
    }
}
