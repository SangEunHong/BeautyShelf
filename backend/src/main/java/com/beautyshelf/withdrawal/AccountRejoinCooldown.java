package com.beautyshelf.withdrawal;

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
@Table(name = "account_rejoin_cooldowns")
public class AccountRejoinCooldown {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    @Column(name = "identifier_type", nullable = false, length = 30)
    private RejoinIdentifierType identifierType;
    @Column(name = "identifier_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String identifierHash;
    @Column(name = "blocked_until", nullable = false)
    private LocalDateTime blockedUntil;
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    protected AccountRejoinCooldown() { }
    public AccountRejoinCooldown(RejoinIdentifierType identifierType, String identifierHash, LocalDateTime blockedUntil, LocalDateTime createdAt) {
        this.identifierType = identifierType;
        this.identifierHash = identifierHash;
        this.blockedUntil = blockedUntil;
        this.createdAt = createdAt;
    }
    public RejoinIdentifierType getIdentifierType() { return identifierType; }
    public String getIdentifierHash() { return identifierHash; }
    public LocalDateTime getBlockedUntil() { return blockedUntil; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
