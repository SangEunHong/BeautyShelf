package com.beautyshelf.auth.email;

import com.beautyshelf.auth.recovery.TokenHashUtil;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationCodeVerifier {

    private final EmailVerificationCodeRepository repository;

    public EmailVerificationCodeVerifier(EmailVerificationCodeRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    VerificationResult verify(
        String email,
        String code,
        EmailVerificationPurpose purpose,
        LocalDateTime now,
        int maxAttempts,
        long signupValidMinutes
    ) {
        EmailVerificationCode verificationCode = repository
            .findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose)
            .orElse(null);
        return verifyLockedCode(verificationCode, code, purpose, now, maxAttempts, signupValidMinutes);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    VerificationResult verifyAccountLinkCode(String email, Long codeId, String code, LocalDateTime now, int maxAttempts) {
        EmailVerificationCode verificationCode = repository
            .findByIdAndEmailAndPurpose(codeId, email, EmailVerificationPurpose.ACCOUNT_LINK)
            .orElse(null);
        return verifyLockedCode(verificationCode, code, EmailVerificationPurpose.ACCOUNT_LINK, now, maxAttempts, 0);
    }

    private VerificationResult verifyLockedCode(
        EmailVerificationCode verificationCode,
        String code,
        EmailVerificationPurpose purpose,
        LocalDateTime now,
        int maxAttempts,
        long signupValidMinutes
    ) {
        if (verificationCode == null || verificationCode.isUsed()) {
            return new VerificationResult(null, VerificationStatus.INVALID);
        }
        if (verificationCode.isExpired(now)) {
            return new VerificationResult(null, VerificationStatus.EXPIRED);
        }
        if (verificationCode.getAttemptCount() >= maxAttempts) {
            return new VerificationResult(null, VerificationStatus.ATTEMPTS_EXCEEDED);
        }
        if (!verificationCode.getCodeHash().equals(TokenHashUtil.sha256(code))) {
            verificationCode.incrementAttemptCount();
            // Return the failure so this transaction commits the attempt before the caller raises an error.
            return new VerificationResult(null, VerificationStatus.INVALID);
        }

        verificationCode.markVerified(now, purpose == EmailVerificationPurpose.SIGNUP ? signupValidMinutes : 0);
        return new VerificationResult(verificationCode, VerificationStatus.VERIFIED);
    }

    record VerificationResult(EmailVerificationCode code, VerificationStatus status) {
    }

    enum VerificationStatus {
        VERIFIED,
        INVALID,
        EXPIRED,
        ATTEMPTS_EXCEEDED
    }
}
