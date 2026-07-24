package com.beautyshelf.user;

import java.time.LocalDateTime;

public record AdminUserSummaryResponse(
    Long id,
    String email,
    String nickname,
    LoginType loginType,
    UserStatus status,
    LocalDateTime createdAt,
    LocalDateTime statusChangedAt,
    boolean chatbotConnected,
    long productCount,
    long productUnitCount
) {

    static AdminUserSummaryResponse from(
        User user,
        boolean chatbotConnected,
        long productCount,
        long productUnitCount
    ) {
        return new AdminUserSummaryResponse(
            user.getId(),
            user.getEmail(),
            user.getNickname(),
            user.getLoginType(),
            user.getStatus(),
            user.getCreatedAt(),
            user.getStatusChangedAt(),
            chatbotConnected,
            productCount,
            productUnitCount
        );
    }
}
