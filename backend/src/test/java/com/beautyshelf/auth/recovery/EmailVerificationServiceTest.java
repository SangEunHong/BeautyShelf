package com.beautyshelf.auth.recovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationCodeRepository;
import com.beautyshelf.auth.email.EmailVerificationException;
import com.beautyshelf.auth.email.EmailVerificationSendRequest;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

class EmailVerificationServiceTest {

    private final EmailVerificationCodeRepository codeRepository = mock(EmailVerificationCodeRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<JavaMailSender> mailSenderProvider = mock(ObjectProvider.class);
    private final Environment environment = mock(Environment.class);
    private final AccountRejoinCooldownService cooldownService = mock(AccountRejoinCooldownService.class);
    private final EmailVerificationService service = new EmailVerificationService(
        codeRepository,
        userRepository,
        mailSenderProvider,
        environment,
        cooldownService,
        "",
        "no-reply@beautyshelf.local",
        "BeautyShelf",
        false,
        5,
        60,
        5
    );

    @Test
    void passwordResetForUnknownEmailUsesDedicatedBadRequestError() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendPasswordResetCode(
            new EmailVerificationSendRequest("missing@example.com")
        )).isInstanceOfSatisfying(EmailVerificationException.class, exception -> {
            assertThat(exception.getCode()).isEqualTo("PASSWORD_RESET_EMAIL_INVALID");
            assertThat(exception.getMessage()).isEqualTo("입력한 이메일을 확인해주세요.");
        });

        verify(codeRepository, never()).save(org.mockito.ArgumentMatchers.any(EmailVerificationCode.class));
    }

    @Test
    void productionNeverLogsVerificationCodesWhenMailIsUnavailable() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{"prod"});

        assertThat((Boolean) ReflectionTestUtils.invokeMethod(service, "shouldLogCode")).isFalse();
    }

    @Test
    void localProfileAllowsDevelopmentCodeLogging() {
        when(environment.getActiveProfiles()).thenReturn(new String[]{"local"});

        assertThat((Boolean) ReflectionTestUtils.invokeMethod(service, "shouldLogCode")).isTrue();
    }
}
