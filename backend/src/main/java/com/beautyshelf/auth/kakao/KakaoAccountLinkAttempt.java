package com.beautyshelf.auth.kakao;

import com.beautyshelf.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "kakao_account_link_attempts")
public class KakaoAccountLinkAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "provider_user_id", nullable = false, length = 100)
    private String providerUserId;

    @Column(name = "verification_code_id")
    private Long verificationCodeId;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected KakaoAccountLinkAttempt() {
    }

    public KakaoAccountLinkAttempt(String tokenHash, User user, String providerUserId, LocalDateTime now, LocalDateTime expiresAt) {
        this.tokenHash = tokenHash;
        this.user = user;
        this.providerUserId = providerUserId;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    public User getUser() {
        return user;
    }

    public String getProviderUserId() {
        return providerUserId;
    }

    public Long getVerificationCodeId() {
        return verificationCodeId;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public boolean isActive(LocalDateTime now) {
        return consumedAt == null && expiresAt.isAfter(now);
    }

    public void setVerificationCodeId(Long verificationCodeId) {
        this.verificationCodeId = verificationCodeId;
        this.emailVerifiedAt = null;
    }

    public void markEmailVerified(LocalDateTime now) {
        this.emailVerifiedAt = now;
    }

    public void consume(LocalDateTime now) {
        this.consumedAt = now;
    }
}
