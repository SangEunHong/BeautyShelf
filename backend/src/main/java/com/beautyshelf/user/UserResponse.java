package com.beautyshelf.user;

import java.time.LocalDateTime;

public record UserResponse(
    Long id,
    String email,
    String nickname,
    LoginType loginType,
    UserRole role,
    UserStatus status,
    boolean termsAgreed,
    boolean privacyAgreed,
    boolean marketingAgreed,
    boolean termsRequired,
    LocalDateTime createdAt
) {

    public static UserResponse from(User user) {
        boolean termsRequired = !user.isTermsAgreed() || !user.isPrivacyAgreed();
        return new UserResponse(
            user.getId(),
            user.getEmail(),
            user.getNickname(),
            user.getLoginType(),
            user.getRole(),
            user.getStatus(),
            user.isTermsAgreed(),
            user.isPrivacyAgreed(),
            user.isMarketingAgreed(),
            termsRequired,
            user.getCreatedAt()
        );
    }
}
