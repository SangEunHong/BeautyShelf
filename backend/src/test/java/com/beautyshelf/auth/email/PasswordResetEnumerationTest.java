package com.beautyshelf.auth.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class PasswordResetEnumerationTest {
    @Test
    void missingWrongExpiredAndExhaustedCodesUseOnePublicError() {
        var repository = mock(EmailVerificationCodeRepository.class);
        var verifier = mock(EmailVerificationCodeVerifier.class);
        var service = new EmailVerificationService(
            repository, verifier, mock(UserRepository.class), mock(EmailSender.class),
            mock(AccountRejoinCooldownService.class),
            Clock.fixed(Instant.parse("2026-09-29T00:00:00Z"), ZoneId.of("Asia/Seoul")),
            5, 60, 5, 30
        );
        var request = new EmailVerificationVerifyRequest("member@example.com", "000000");

        for (var status : new EmailVerificationCodeVerifier.VerificationStatus[] {
            EmailVerificationCodeVerifier.VerificationStatus.INVALID,
            EmailVerificationCodeVerifier.VerificationStatus.EXPIRED,
            EmailVerificationCodeVerifier.VerificationStatus.ATTEMPTS_EXCEEDED
        }) {
            when(verifier.verify(eq("member@example.com"), eq("000000"),
                eq(EmailVerificationPurpose.PASSWORD_RESET), any(), eq(5), eq(30L)))
                .thenReturn(new EmailVerificationCodeVerifier.VerificationResult(null, status));

            assertThatThrownBy(() -> service.verifyPasswordResetCode(request))
                .isInstanceOfSatisfying(EmailVerificationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("PASSWORD_RESET_CODE_INVALID");
                    assertThat(exception.getMessage()).isEqualTo("인증번호가 올바르지 않거나 만료되었습니다. 다시 발급해주세요.");
                });
        }
    }
}
