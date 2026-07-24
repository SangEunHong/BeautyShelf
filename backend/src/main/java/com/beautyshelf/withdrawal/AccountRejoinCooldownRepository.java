package com.beautyshelf.withdrawal;

import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRejoinCooldownRepository extends JpaRepository<AccountRejoinCooldown, Long> {
    Optional<AccountRejoinCooldown> findByIdentifierTypeAndIdentifierHash(RejoinIdentifierType identifierType, String identifierHash);
    @Modifying
    @Query(value = "INSERT INTO account_rejoin_cooldowns (identifier_type, identifier_hash, blocked_until, created_at) VALUES (:identifierType, :identifierHash, :blockedUntil, :createdAt) ON DUPLICATE KEY UPDATE blocked_until = VALUES(blocked_until), created_at = VALUES(created_at)", nativeQuery = true)
    void upsert(@Param("identifierType") String identifierType, @Param("identifierHash") String identifierHash, @Param("blockedUntil") LocalDateTime blockedUntil, @Param("createdAt") LocalDateTime createdAt);
    @Modifying
    int deleteByBlockedUntilBefore(LocalDateTime blockedUntil);
}
