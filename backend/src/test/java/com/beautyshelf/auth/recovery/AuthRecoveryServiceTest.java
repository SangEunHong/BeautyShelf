package com.beautyshelf.auth.recovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationPurpose;
import com.beautyshelf.auth.email.EmailVerificationResponse;
import com.beautyshelf.auth.email.EmailVerificationSendRequest;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.email.EmailVerificationVerifyRequest;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

public class AuthRecoveryServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordResetTokenRepository passwordResetTokenRepository = mock(PasswordResetTokenRepository.class);
    private final EmailVerificationService emailVerificationService = mock(EmailVerificationService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final Clock clock = Clock.fixed(
        Instant.parse("2026-07-03T00:00:00Z"),
        ZoneId.of("Asia/Seoul")
    );
    private final AuthRecoveryService authRecoveryService = new AuthRecoveryService(
        userRepository,
        passwordResetTokenRepository,
        emailVerificationService,
        passwordEncoder,
        clock
    );

    @Test
    public void findIdReturnsMaskedEmails() {
        User member = user(1L, "beauty@example.com", "nickname");
        member.setSignupPersonalInfo("Beauty", com.beautyshelf.user.Gender.FEMALE);
        when(userRepository.findAllByNameAndNickname("Beauty", "nickname"))
            .thenReturn(List.of(member));

        FindIdResponse response = authRecoveryService.findId(new FindIdRequest(" Beauty ", " nickname "));

        assertThat(response.maskedEmails()).containsExactly("bea***@example.com");
    }

    @Test
    public void findIdReturnsEmptyListWhenNicknameDoesNotExist() {
        when(userRepository.findAllByNameAndNickname("Missing", "missing")).thenReturn(List.of());

        FindIdResponse response = authRecoveryService.findId(new FindIdRequest("Missing", "missing"));

        assertThat(response.maskedEmails()).isEmpty();
    }

    @Test
    public void emailLookupSendsOnlyToAccountEmailAndRevealsFullEmailAfterVerification() {
        User member = user(1L, "beauty@example.com", "nickname");
        member.setSignupPersonalInfo("Beauty", com.beautyshelf.user.Gender.FEMALE);
        when(userRepository.findAllByNameAndNickname("Beauty", "nickname")).thenReturn(List.of(member));
        when(emailVerificationService.sendEmailLookupCode("beauty@example.com"))
            .thenReturn(new EmailVerificationResponse(false, "sent"));

        authRecoveryService.sendEmailLookupCode(new FindIdRequest("Beauty", "nickname"));
        verify(emailVerificationService).sendEmailLookupCode("beauty@example.com");

        EmailVerificationCode code = new EmailVerificationCode("beauty@example.com", "hash",
            EmailVerificationPurpose.EMAIL_LOOKUP, LocalDateTime.of(2026, 7, 3, 9, 0),
            LocalDateTime.of(2026, 7, 3, 9, 5));
        ReflectionTestUtils.setField(code, "id", 42L);
        when(emailVerificationService.verifyEmailLookupCode("beauty@example.com", "123456")).thenReturn(code);
        EmailLookupVerifiedResponse response = authRecoveryService.verifyEmailLookupCode(
            new EmailLookupVerifyRequest("Beauty", "nickname", "123456"));
        verify(emailVerificationService).consumeEmailLookupVerification("beauty@example.com", 42L);
        assertThat(response.email()).isEqualTo("beauty@example.com");
    }

    @Test
    public void incorrectNameAndNicknameDoNotSendOrRevealEmail() {
        when(userRepository.findAllByNameAndNickname("Wrong", "nickname")).thenReturn(List.of());
        assertThat(authRecoveryService.findId(new FindIdRequest("Wrong", "nickname")).maskedEmails()).isEmpty();
        assertThatThrownBy(() -> authRecoveryService.sendEmailLookupCode(new FindIdRequest("Wrong", "nickname")))
            .isInstanceOf(IllegalArgumentException.class).hasMessage("일치하는 회원 정보를 찾을 수 없습니다.");
        verify(emailVerificationService, never()).sendEmailLookupCode(any());
    }

    @Test
    public void requestPasswordResetDelegatesToCodeFlowWithoutReturningDevUrl() {
        when(emailVerificationService.sendPasswordResetCode(any(EmailVerificationSendRequest.class)))
            .thenReturn(new EmailVerificationResponse(false, "requested"));

        PasswordResetResponse response = authRecoveryService.requestPasswordReset(
            new PasswordResetRequest("beauty@example.com")
        );

        verify(emailVerificationService).sendPasswordResetCode(new EmailVerificationSendRequest("beauty@example.com"));
        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
        assertThat(response.message()).contains("인증번호");
    }

    @Test
    public void sendPasswordResetCodePreservesGenericResponse() {
        EmailVerificationResponse response = new EmailVerificationResponse(
            false, "입력한 이메일이 등록된 계정이면 인증번호를 보냈습니다."
        );
        when(emailVerificationService.sendPasswordResetCode(any(EmailVerificationSendRequest.class)))
            .thenReturn(response);

        assertThat(authRecoveryService.sendPasswordResetCode(
            new EmailVerificationSendRequest("missing@example.com")
        )).isEqualTo(response);
    }

    @Test
    public void verifyPasswordResetCodeCreatesAHashedOneTimeToken() {
        User user = user(1L, "beauty@example.com", "nickname");
        EmailVerificationCode code = new EmailVerificationCode(
            "beauty@example.com",
            "code-hash",
            EmailVerificationPurpose.PASSWORD_RESET,
            LocalDateTime.of(2026, 7, 3, 9, 0),
            LocalDateTime.of(2026, 7, 3, 9, 5)
        );
        when(emailVerificationService.verifyPasswordResetCode(any(EmailVerificationVerifyRequest.class))).thenReturn(code);
        when(userRepository.findByEmail("beauty@example.com")).thenReturn(Optional.of(user));
        when(passwordResetTokenRepository.findAllByUserIdAndUsedFalse(1L)).thenReturn(List.of());

        PasswordResetCodeVerificationResponse response = authRecoveryService.verifyPasswordResetCode(
            new EmailVerificationVerifyRequest("beauty@example.com", "123456")
        );

        ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(captor.capture());
        assertThat(response.verified()).isTrue();
        assertThat(response.resetToken()).isNotBlank();
        assertThat(captor.getValue().getTokenHash()).isEqualTo(TokenHashUtil.sha256(response.resetToken()));
        assertThat(captor.getValue().getExpiresAt()).isEqualTo(LocalDateTime.of(2026, 7, 3, 9, 30));
    }

    @Test
    public void confirmPasswordResetUpdatesPasswordAndConsumesTokenAndVerification() {
        String rawToken = "raw-token";
        User user = user(1L, "beauty@example.com", "nickname");
        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            TokenHashUtil.sha256(rawToken),
            LocalDateTime.of(2026, 7, 3, 9, 30)
        );
        when(passwordResetTokenRepository.findByTokenHash(TokenHashUtil.sha256(rawToken)))
            .thenReturn(Optional.of(resetToken));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("newPassword123!", user.getPassword())).thenReturn(false);
        when(passwordEncoder.encode("newPassword123!")).thenReturn("encoded-password");

        PasswordResetResponse response = authRecoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest(rawToken, "newPassword123!", "newPassword123!")
        );

        assertThat(response.message()).contains("비밀번호가 변경");
        assertThat(user.getPassword()).isEqualTo("encoded-password");
        assertThat(user.getAuthVersion()).isEqualTo(1L);
        assertThat(resetToken.isUsed()).isTrue();
        verify(emailVerificationService).markLatestPasswordResetVerificationUsed("beauty@example.com");
    }

    @Test
    public void confirmPasswordResetRejectsPasswordMismatch() {
        assertThatThrownBy(() -> authRecoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest("token", "newPassword123!", "different123!")
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("일치");
    }

    @Test
    public void confirmPasswordResetRejectsExpiredToken() {
        String rawToken = "raw-token";
        PasswordResetToken resetToken = new PasswordResetToken(
            user(1L, "beauty@example.com", "nickname"),
            TokenHashUtil.sha256(rawToken),
            LocalDateTime.of(2026, 7, 3, 8, 59)
        );
        when(passwordResetTokenRepository.findByTokenHash(TokenHashUtil.sha256(rawToken)))
            .thenReturn(Optional.of(resetToken));

        assertThatThrownBy(() -> authRecoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest(rawToken, "newPassword123!", "newPassword123!")
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("만료");
    }

    @Test
    public void confirmPasswordResetRejectsCurrentPasswordReuse() {
        String rawToken = "raw-token";
        User user = user(1L, "beauty@example.com", "nickname");
        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            TokenHashUtil.sha256(rawToken),
            LocalDateTime.of(2026, 7, 3, 9, 30)
        );
        when(passwordResetTokenRepository.findByTokenHash(TokenHashUtil.sha256(rawToken)))
            .thenReturn(Optional.of(resetToken));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("newPassword123!", user.getPassword())).thenReturn(true);

        assertThatThrownBy(() -> authRecoveryService.confirmPasswordReset(
            new PasswordResetConfirmRequest(rawToken, "newPassword123!", "newPassword123!")
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("이전과 다른");
        assertThat(user.getAuthVersion()).isZero();
    }

    @Test
    public void verifyPasswordResetCodeRejectsKakaoOnlyAccount() {
        EmailVerificationCode code = new EmailVerificationCode(
            "kakao@example.com",
            "code-hash",
            EmailVerificationPurpose.PASSWORD_RESET,
            LocalDateTime.of(2026, 7, 3, 9, 0),
            LocalDateTime.of(2026, 7, 3, 9, 5)
        );
        User kakaoUser = new User("kakao@example.com", "generated", "kakao", LoginType.KAKAO);
        when(emailVerificationService.verifyPasswordResetCode(any(EmailVerificationVerifyRequest.class))).thenReturn(code);
        when(userRepository.findByEmail("kakao@example.com")).thenReturn(Optional.of(kakaoUser));

        assertThatThrownBy(() -> authRecoveryService.verifyPasswordResetCode(
            new EmailVerificationVerifyRequest("kakao@example.com", "123456")
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("인증번호");
        verify(passwordResetTokenRepository, never()).save(any(PasswordResetToken.class));
    }

    private User user(Long id, String email, String nickname) {
        User user = new User(email, "old-password", nickname, LoginType.LOCAL);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
