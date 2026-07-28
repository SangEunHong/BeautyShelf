package com.beautyshelf.auth.recovery;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.email.EmailDeliveryException;
import com.beautyshelf.auth.email.EmailSender;
import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationCodeRepository;
import com.beautyshelf.auth.email.EmailVerificationException;
import com.beautyshelf.auth.email.EmailVerificationSendRequest;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.util.Optional;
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
    void passwordResetForUnknownEmailUsesDedicatedBadRequestError() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendPasswordResetCode(
            new EmailVerificationSendRequest("missing@example.com")
        )).isInstanceOfSatisfying(EmailVerificationException.class, exception ->
            org.assertj.core.api.Assertions.assertThat(exception.getCode())
                .isEqualTo("PASSWORD_RESET_EMAIL_INVALID")
        );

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
}