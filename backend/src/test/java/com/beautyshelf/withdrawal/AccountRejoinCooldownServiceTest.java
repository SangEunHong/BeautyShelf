package com.beautyshelf.withdrawal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AccountRejoinCooldownServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-07-21T00:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final AccountRejoinCooldownRepository repository = mock(AccountRejoinCooldownRepository.class);
    private final AccountIdentifierHasher hasher = new AccountIdentifierHasher("test-account-withdrawal-secret-at-least-32-characters");
    private final AccountRejoinCooldownService service = new AccountRejoinCooldownService(repository, hasher, CLOCK, 7);

    @Test
    void createsEmailCooldownUsingOnlyHmacHash() {
        LocalDateTime now = LocalDateTime.now(CLOCK);
        service.createCooldownForEmail("person@example.com", now);
        String hash = hasher.hashEmail("person@example.com");
        assertThat(hash).hasSize(64).doesNotContain("person@example.com");
        verify(repository).upsert(eq("EMAIL"), eq(hash), eq(now.plusDays(7)), eq(now));
    }

    @Test
    void blocksOnlyUntilTheExactBlockedUntilTime() {
        LocalDateTime now = LocalDateTime.now(CLOCK);
        when(repository.findByIdentifierTypeAndIdentifierHash(any(), any())).thenReturn(Optional.of(new AccountRejoinCooldown(RejoinIdentifierType.EMAIL, hasher.hashEmail("person@example.com"), now.plusMinutes(1), now)));
        assertThatThrownBy(() -> service.assertEmailRegistrationAllowed("person@example.com"))
            .isInstanceOfSatisfying(RejoinCooldownActiveException.class, exception -> assertThat(exception.getAvailableAt()).isEqualTo(now.plusMinutes(1)));
        when(repository.findByIdentifierTypeAndIdentifierHash(any(), any())).thenReturn(Optional.of(new AccountRejoinCooldown(RejoinIdentifierType.EMAIL, hasher.hashEmail("person@example.com"), now, now.minusDays(7))));
        service.assertEmailRegistrationAllowed("person@example.com");
    }

    @Test
    void deletesOnlyExpiredCooldownRows() {
        when(repository.deleteByBlockedUntilBefore(LocalDateTime.now(CLOCK))).thenReturn(2);
        assertThat(service.deleteExpiredCooldowns()).isEqualTo(2);
    }
}
