package com.beautyshelf.auth.recovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

public class AuthRecoveryServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordResetTokenRepository passwordResetTokenRepository = mock(PasswordResetTokenRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final Environment environment = mock(Environment.class);
    private final Clock clock = Clock.fixed(
        Instant.parse("2026-07-03T00:00:00Z"),
        ZoneId.of("Asia/Seoul")
    );
    private final AuthRecoveryService authRecoveryService = new AuthRecoveryService(
        userRepository,
        passwordResetTokenRepository,
        passwordEncoder,
        environment,
        clock,
        "http://localhost:5173"
    );

    @Test
    public void findIdReturnsMaskedEmails() {
        when(userRepository.findAllByNickname("상은"))
            .thenReturn(List.of(user(1L, "beauty@example.com", "상은")));

        FindIdResponse response = authRecoveryService.findId(new FindIdRequest(" 상은 "));

        assertThat(response.maskedEmails()).containsExactly("bea***@example.com");
    }

    @Test
    public void findIdReturnsEmptyListWhenNicknameDoesNotExist() {
        when(userRepository.findAllByNickname("없음")).thenReturn(List.of());

        FindIdResponse response = authRecoveryService.findId(new FindIdRequest("없음"));

        assertThat(response.maskedEmails()).isEmpty();
    }

    @Test
    public void requestPasswordResetCreatesHashedTokenAndDevUrlForExistingEmail() {
        User user = user(1L, "beauty@example.com", "상은");
        when(userRepository.findByEmail("beauty@example.com")).thenReturn(Optional.of(user));
        when(environment.getActiveProfiles()).thenReturn(new String[] {"local"});

        PasswordResetResponse response = authRecoveryService.requestPasswordReset(
            new PasswordResetRequest(" Beauty@Example.com ")
        );

        ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(captor.capture());
        PasswordResetToken token = captor.getValue();
        assertThat(token.getTokenHash()).hasSize(64);
        assertThat(token.getTokenHash()).doesNotContain("reset-password");
        assertThat(token.getExpiresAt()).isEqualTo(LocalDateTime.of(2026, 7, 3, 9, 30));
        assertThat(response.devResetUrl()).startsWith("http://localhost:5173/reset-password?token=");
    }

    @Test
    public void requestPasswordResetDoesNotCreateTokenForMissingEmail() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        PasswordResetResponse response = authRecoveryService.requestPasswordReset(
            new PasswordResetRequest("missing@example.com")
        );

        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
        assertThat(response.devResetUrl()).isNull();
    }

    @Test
    public void confirmPasswordResetUpdatesPasswordAndMarksTokenUsed() {
        String rawToken = "raw-token";
        User user = user(1L, "beauty@example.com", "상은");
        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            TokenHashUtil.sha256(rawToken),
            LocalDateTime.of(2026, 7, 3, 9, 30)
        );
        when(passwordResetTokenRepository.findByTokenHash(TokenHashUtil.sha256(rawToken)))
            .thenReturn(Optional.of(resetToken));
        when(passwordEncoder.encode("newPassword123!")).thenReturn("encoded-password");

        PasswordResetResponse response = authRecoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest(rawToken, "newPassword123!", "newPassword123!")
        );

        assertThat(response.message()).isEqualTo("비밀번호가 변경되었습니다.");
        assertThat(user.getPassword()).isEqualTo("encoded-password");
        assertThat(resetToken.isUsed()).isTrue();
    }

    @Test
    public void confirmPasswordResetRejectsPasswordMismatch() {
        assertThatThrownBy(() -> authRecoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest("token", "newPassword123!", "different123!")
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("confirmation");
    }

    @Test
    public void confirmPasswordResetRejectsExpiredToken() {
        String rawToken = "raw-token";
        PasswordResetToken resetToken = new PasswordResetToken(
            user(1L, "beauty@example.com", "상은"),
            TokenHashUtil.sha256(rawToken),
            LocalDateTime.of(2026, 7, 3, 8, 59)
        );
        when(passwordResetTokenRepository.findByTokenHash(TokenHashUtil.sha256(rawToken)))
            .thenReturn(Optional.of(resetToken));

        assertThatThrownBy(() -> authRecoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest(rawToken, "newPassword123!", "newPassword123!")
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("expired");
    }

    private User user(Long id, String email, String nickname) {
        User user = new User(email, "old-password", nickname, LoginType.LOCAL);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
