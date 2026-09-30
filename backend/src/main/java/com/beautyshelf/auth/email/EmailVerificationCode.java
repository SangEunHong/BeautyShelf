package com.beautyshelf.auth.email;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_verification_codes")
public class EmailVerificationCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EmailVerificationPurpose purpose;

    @Column(nullable = false)
    private boolean verified;

    @Column(nullable = false)
    private boolean used;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "signup_valid_until")
    private LocalDateTime signupValidUntil;

    protected EmailVerificationCode() {
    }

    public Long getId() {
        return id;
    }

    public EmailVerificationCode(
        String email,
        String codeHash,
        EmailVerificationPurpose purpose,
        LocalDateTime createdAt,
        LocalDateTime expiresAt
    ) {
        this.email = email;
        this.codeHash = codeHash;
        this.purpose = purpose;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public String getEmail() {
        return email;
    }

    public EmailVerificationPurpose getPurpose() {
        return purpose;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isVerified() {
        return verified;
    }

    public boolean isUsed() {
        return used;
    }

    public boolean isExpired(LocalDateTime now) {
        return !expiresAt.isAfter(now);
    }

    public void incrementAttemptCount() {
        attemptCount++;
    }

    public boolean isSignupValid(LocalDateTime now) {
        return purpose == EmailVerificationPurpose.SIGNUP
            && verifiedAt != null
            && signupValidUntil != null
            && signupValidUntil.isAfter(now)
            && !used;
    }

    public void markVerified(LocalDateTime now, long signupValidMinutes) {
        verified = true;
        verifiedAt = now;
        if (purpose == EmailVerificationPurpose.SIGNUP) {
            signupValidUntil = now.plusMinutes(signupValidMinutes);
        }
    }

    public void markUsed(LocalDateTime now) {
        used = true;
        usedAt = now;
    }

}
