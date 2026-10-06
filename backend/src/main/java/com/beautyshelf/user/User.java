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
import jakarta.persistence.Version;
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

    @Column(nullable = false, unique = true, length = 100)
    private String nickname;

    @Column(length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Gender gender;

    @Enumerated(EnumType.STRING)
    @Column(name = "login_type", nullable = false, length = 30)
    private LoginType loginType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserRole role = UserRole.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "status_changed_at")
    private LocalDateTime statusChangedAt;

    @Column(name = "status_reason", length = 255)
    private String statusReason;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "auth_version", nullable = false)
    private long authVersion;

    @Version
    @Column(nullable = false)
    private long version;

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
        this(
            email,
            password,
            nickname,
            loginType,
            UserRole.USER,
            UserStatus.ACTIVE,
            termsAgreed,
            privacyAgreed,
            marketingAgreed,
            termsAgreedAt,
            privacyAgreedAt,
            marketingAgreedAt
        );
    }

    private User(
        String email,
        String password,
        String nickname,
        LoginType loginType,
        UserRole role,
        UserStatus status,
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
        this.role = role;
        this.status = status;
        this.termsAgreed = termsAgreed;
        this.privacyAgreed = privacyAgreed;
        this.marketingAgreed = marketingAgreed;
        this.termsAgreedAt = termsAgreedAt;
        this.privacyAgreedAt = privacyAgreedAt;
        this.marketingAgreedAt = marketingAgreedAt;
    }

    public static User createAdmin(String email, String password, String nickname) {
        LocalDateTime agreedAt = LocalDateTime.now();
        return new User(
            email,
            password,
            nickname,
            LoginType.LOCAL,
            UserRole.ADMIN,
            UserStatus.ACTIVE,
            true,
            true,
            false,
            agreedAt,
            agreedAt,
            null
        );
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

    public String getName() {
        return name;
    }

    public Gender getGender() {
        return gender;
    }

    public LoginType getLoginType() {
        return loginType;
    }

    public UserRole getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public LocalDateTime getStatusChangedAt() {
        return statusChangedAt;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public LocalDateTime getWithdrawnAt() {
        return withdrawnAt;
    }

    public long getAuthVersion() {
        return authVersion;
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

    public void setSignupPersonalInfo(String name, Gender gender) {
        this.name = name;
        this.gender = gender;
    }

    public void updatePassword(String password) {
        this.password = password;
        revokeTokens();
    }

    public void revokeTokens() {
        authVersion++;
    }

    public void suspend(String reason) {
        if (status != UserStatus.ACTIVE) {
            throw new IllegalStateException("Only active users can be suspended.");
        }

        status = UserStatus.SUSPENDED;
        statusChangedAt = LocalDateTime.now();
        statusReason = normalizeReason(reason);
    }

    public void activate() {
        if (status == UserStatus.WITHDRAWN) {
            throw new IllegalStateException("Withdrawn users cannot be reactivated.");
        }
        if (status != UserStatus.SUSPENDED) {
            throw new IllegalStateException("Only suspended users can be activated.");
        }

        status = UserStatus.ACTIVE;
        statusChangedAt = LocalDateTime.now();
        statusReason = null;
    }

    public void withdraw() {
        if (status == UserStatus.WITHDRAWN) {
            throw new IllegalStateException("User is already withdrawn.");
        }

        LocalDateTime now = LocalDateTime.now();
        status = UserStatus.WITHDRAWN;
        statusChangedAt = now;
        withdrawnAt = now;
        statusReason = null;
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
        if (role == null) {
            role = UserRole.USER;
        }
        if (status == null) {
            status = UserStatus.ACTIVE;
        }
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return null;
        }
        return reason.trim();
    }
}
