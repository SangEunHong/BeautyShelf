package com.beautyshelf.user;

import com.beautyshelf.product.UsageStatus;
import java.time.LocalDateTime;
import java.util.Map;

public record AdminUserDetailResponse(
    Long id,
    String email,
    String nickname,
    LoginType loginType,
    UserStatus status,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    LocalDateTime statusChangedAt,
    String statusReason,
    boolean socialConnected,
    boolean chatbotConnected,
    long productCount,
    long productUnitCount,
    Map<UsageStatus, Long> productUnitStatusCounts,
    boolean termsAgreed,
    boolean privacyAgreed,
    boolean marketingAgreed,
    boolean termsRequired
) {

    static AdminUserDetailResponse from(
        User user,
        boolean socialConnected,
        boolean chatbotConnected,
        long productCount,
        long productUnitCount,
        Map<UsageStatus, Long> productUnitStatusCounts
    ) {
        return new AdminUserDetailResponse(
            user.getId(),
            user.getEmail(),
            user.getNickname(),
            user.getLoginType(),
            user.getStatus(),
            user.getCreatedAt(),
            user.getUpdatedAt(),
            user.getStatusChangedAt(),
            user.getStatusReason(),
            socialConnected,
            chatbotConnected,
            productCount,
            productUnitCount,
            productUnitStatusCounts,
            user.isTermsAgreed(),
            user.isPrivacyAgreed(),
            user.isMarketingAgreed(),
            !user.isTermsAgreed() || !user.isPrivacyAgreed()
        );
    }
}
