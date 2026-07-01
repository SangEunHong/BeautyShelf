package com.beautyshelf.user;

import java.time.LocalDateTime;

public record UserResponse(
    Long id,
    String email,
    String nickname,
    LoginType loginType,
    LocalDateTime createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
            user.getId(),
            user.getEmail(),
            user.getNickname(),
            user.getLoginType(),
            user.getCreatedAt()
        );
    }
}
