package com.beautyshelf.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 100)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(name = "login_type", nullable = false, length = 30)
    private LoginType loginType;

    @Column(name = "terms_agreed", nullable = false)
    private boolean termsAgreed;

    @Column(name = "privacy_agreed", nullable = false)
    private boolean privacyAgreed;

    @Column(name = "marketing_agreed", nullable = false)
    private boolean marketingAgreed;

    @Column(name = "terms_agreed_at")
    private LocalDateTime termsAgreedAt;

    @Column(name = "privacy_agreed_at")
    private LocalDateTime privacyAgreedAt;

    @Column(name = "marketing_agreed_at")
    private LocalDateTime marketingAgreedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected User() {
    }

    public User(String email, String password, String nickname, LoginType loginType) {
        this(email, password, nickname, loginType, false, false, false, null, null, null);
    }

    public User(
        String email,
        String password,
        String nickname,
        LoginType loginType,
        boolean termsAgreed,
        boolean privacyAgreed,
        boolean marketingAgreed,
        LocalDateTime termsAgreedAt,
        LocalDateTime privacyAgreedAt,
        LocalDateTime marketingAgreedAt
    ) {
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.loginType = loginType;
        this.termsAgreed = termsAgreed;
        this.privacyAgreed = privacyAgreed;
        this.marketingAgreed = marketingAgreed;
        this.termsAgreedAt = termsAgreedAt;
        this.privacyAgreedAt = privacyAgreedAt;
        this.marketingAgreedAt = marketingAgreedAt;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public String getNickname() {
        return nickname;
    }

    public LoginType getLoginType() {
        return loginType;
    }

    public boolean isTermsAgreed() {
        return termsAgreed;
    }

    public boolean isPrivacyAgreed() {
        return privacyAgreed;
    }

    public boolean isMarketingAgreed() {
        return marketingAgreed;
    }

    public LocalDateTime getTermsAgreedAt() {
        return termsAgreedAt;
    }

    public LocalDateTime getPrivacyAgreedAt() {
        return privacyAgreedAt;
    }

    public LocalDateTime getMarketingAgreedAt() {
        return marketingAgreedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void updateNickname(String nickname) {
        this.nickname = nickname;
    }

    public void updatePassword(String password) {
        this.password = password;
    }

    public void updateTermsAgreement(boolean marketingAgreed) {
        LocalDateTime now = LocalDateTime.now();
        termsAgreed = true;
        privacyAgreed = true;
        if (termsAgreedAt == null) {
            termsAgreedAt = now;
        }
        if (privacyAgreedAt == null) {
            privacyAgreedAt = now;
        }
        this.marketingAgreed = marketingAgreed;
        marketingAgreedAt = marketingAgreed ? (marketingAgreedAt == null ? now : marketingAgreedAt) : null;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
