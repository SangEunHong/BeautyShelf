package com.beautyshelf.auth.recovery;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.email.EmailDeliveryException;
import com.beautyshelf.auth.email.EmailSender;
import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationCodeRepository;
import com.beautyshelf.auth.email.EmailVerificationPurpose;
import com.beautyshelf.auth.email.EmailVerificationSendRequest;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.util.Optional;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class EmailVerificationServiceTest {

    private final EmailVerificationCodeRepository codeRepository = mock(EmailVerificationCodeRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final EmailSender emailSender = mock(EmailSender.class);
    private final AccountRejoinCooldownService cooldownService = mock(AccountRejoinCooldownService.class);
    private final EmailVerificationService service = new EmailVerificationService(
        codeRepository,
        userRepository,
        emailSender,
        cooldownService,
        5,
        60,
        5,
        30
    );

    @Test
    void passwordResetForUnknownEmailReturnsGenericSuccessWithoutSendingMail() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        var response = service.sendPasswordResetCode(new EmailVerificationSendRequest("missing@example.com"));

        assertThat(response.message()).isEqualTo("입력한 이메일이 등록된 계정이면 인증번호를 보냈습니다.");
        verify(emailSender, never()).send(any());
        verify(codeRepository, never()).save(any(EmailVerificationCode.class));
    }

    @Test
    void passwordResetForExistingLocalAccountHasSameResponseAndSendsMail() {
        when(userRepository.findByEmail("member@example.com"))
            .thenReturn(Optional.of(new User("member@example.com", "encoded", "member", LoginType.LOCAL)));

        var response = service.sendPasswordResetCode(new EmailVerificationSendRequest("member@example.com"));

        assertThat(response.message()).isEqualTo("입력한 이메일이 등록된 계정이면 인증번호를 보냈습니다.");
        verify(emailSender).send(any());
        verify(codeRepository).save(any(EmailVerificationCode.class));
    }

    @Test
    void passwordResetResendCooldownHasSameExternalResponseAndDoesNotSendAgain() {
        when(userRepository.findByEmail("member@example.com"))
            .thenReturn(Optional.of(new User("member@example.com", "encoded", "member", LoginType.LOCAL)));
        when(codeRepository.existsByEmailAndPurposeAndCreatedAtAfter(
            org.mockito.ArgumentMatchers.eq("member@example.com"),
            org.mockito.ArgumentMatchers.eq(EmailVerificationPurpose.PASSWORD_RESET),
            any()
        )).thenReturn(true);

        var existing = service.sendPasswordResetCode(new EmailVerificationSendRequest("member@example.com"));
        var missing = service.sendPasswordResetCode(new EmailVerificationSendRequest("missing@example.com"));

        assertThat(existing).isEqualTo(missing);
        verify(emailSender, never()).send(any());
        verify(codeRepository, never()).save(any(EmailVerificationCode.class));
    }

    @Test
    void failedSignupDeliveryDoesNotPersistVerificationCode() {
        org.mockito.Mockito.doThrow(new EmailDeliveryException("delivery failed"))
            .when(emailSender)
            .send(any());

        assertThatThrownBy(() -> service.sendSignupCode(
            new EmailVerificationSendRequest("new@example.com")
        )).isInstanceOf(IllegalArgumentException.class);

        verify(codeRepository, never()).save(any(EmailVerificationCode.class));
    }

    @Test
    void verifiedSignupRemainsValidAfterCodeExpiryUntilSignupWindowEnds() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-09-16T00:20:00Z"), ZoneId.of("Asia/Seoul"));
        EmailVerificationService fixedService = new EmailVerificationService(
            codeRepository, userRepository, emailSender, cooldownService, fixedClock, 5, 60, 5, 30
        );
        EmailVerificationCode code = new EmailVerificationCode("new@example.com", "hash", EmailVerificationPurpose.SIGNUP,
            java.time.LocalDateTime.of(2026, 9, 16, 9, 0),
            java.time.LocalDateTime.of(2026, 9, 16, 9, 5));
        code.markVerified(java.time.LocalDateTime.of(2026, 9, 16, 9, 0), 30);
        when(codeRepository.findFirstByEmailAndPurposeAndVerifiedTrueAndUsedFalseOrderByVerifiedAtDesc(
            "new@example.com", EmailVerificationPurpose.SIGNUP)).thenReturn(Optional.of(code));

        org.assertj.core.api.Assertions.assertThat(fixedService.getValidSignupVerification("new@example.com")).isSameAs(code);
    }

    @Test
    void verifiedSignupIsRejectedAfterSignupWindowEnds() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-09-16T00:30:00Z"), ZoneId.of("Asia/Seoul"));
        EmailVerificationService fixedService = new EmailVerificationService(
            codeRepository, userRepository, emailSender, cooldownService, fixedClock, 5, 60, 5, 30
        );
        EmailVerificationCode code = new EmailVerificationCode("new@example.com", "hash", EmailVerificationPurpose.SIGNUP,
            java.time.LocalDateTime.of(2026, 9, 16, 9, 0),
            java.time.LocalDateTime.of(2026, 9, 16, 9, 5));
        code.markVerified(java.time.LocalDateTime.of(2026, 9, 16, 9, 0), 30);
        when(codeRepository.findFirstByEmailAndPurposeAndVerifiedTrueAndUsedFalseOrderByVerifiedAtDesc(
            "new@example.com", EmailVerificationPurpose.SIGNUP)).thenReturn(Optional.of(code));

        assertThatThrownBy(() -> fixedService.getValidSignupVerification("new@example.com"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
