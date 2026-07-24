package com.beautyshelf.withdrawal;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AccountRejoinCooldownService {
    private final AccountRejoinCooldownRepository cooldownRepository;
    private final AccountIdentifierHasher identifierHasher;
    private final Clock clock;
    private final int cooldownDays;
    public AccountRejoinCooldownService(AccountRejoinCooldownRepository cooldownRepository, AccountIdentifierHasher identifierHasher, Clock clock, @Value("${app.account-rejoin.cooldown-days:7}") int cooldownDays) {
        if (cooldownDays < 1) throw new IllegalArgumentException("ACCOUNT_REJOIN_COOLDOWN_DAYS must be at least 1.");
        this.cooldownRepository = cooldownRepository;
        this.identifierHasher = identifierHasher;
        this.clock = clock;
        this.cooldownDays = cooldownDays;
    }
    @Transactional public void createCooldownForEmail(String normalizedEmail, LocalDateTime now) { createCooldown(RejoinIdentifierType.EMAIL, identifierHasher.hashEmail(normalizedEmail), now); }
    @Transactional public void createCooldownForKakaoProviderId(String providerUserId, LocalDateTime now) { createCooldown(RejoinIdentifierType.KAKAO_PROVIDER_ID, identifierHasher.hashKakaoProviderId(providerUserId), now); }
    @Transactional(readOnly = true) public void assertEmailRegistrationAllowed(String email) { if (StringUtils.hasText(email)) assertAllowed(RejoinIdentifierType.EMAIL, identifierHasher.hashEmail(normalizeEmail(email))); }
    @Transactional(readOnly = true) public void assertKakaoRegistrationAllowed(String providerUserId, String email) {
        assertAllowed(RejoinIdentifierType.KAKAO_PROVIDER_ID, identifierHasher.hashKakaoProviderId(providerUserId));
        if (StringUtils.hasText(email)) assertAllowed(RejoinIdentifierType.EMAIL, identifierHasher.hashEmail(normalizeEmail(email)));
    }
    @Transactional public int deleteExpiredCooldowns() { return cooldownRepository.deleteByBlockedUntilBefore(now()); }
    private void createCooldown(RejoinIdentifierType identifierType, String identifierHash, LocalDateTime now) { cooldownRepository.upsert(identifierType.name(), identifierHash, now.plusDays(cooldownDays), now); }
    private void assertAllowed(RejoinIdentifierType identifierType, String identifierHash) {
        cooldownRepository.findByIdentifierTypeAndIdentifierHash(identifierType, identifierHash).filter(cooldown -> cooldown.getBlockedUntil().isAfter(now())).ifPresent(cooldown -> { throw new RejoinCooldownActiveException(cooldown.getBlockedUntil()); });
    }
    private LocalDateTime now() { return LocalDateTime.now(clock); }
    private String normalizeEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }
}
