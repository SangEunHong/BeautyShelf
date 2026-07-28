package com.beautyshelf.auth.email;

import com.beautyshelf.auth.recovery.TokenHashUtil;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EmailVerificationService {
    private static final int CODE_BOUND = 1_000_000;

    private final EmailVerificationCodeRepository emailVerificationCodeRepository;
    private final UserRepository userRepository;
    private final EmailSender emailSender;
    private final AccountRejoinCooldownService cooldownService;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final long expirationMinutes;
    private final long resendSeconds;
    private final int maxAttempts;
    private final long signupValidMinutes;

    public EmailVerificationService(
        EmailVerificationCodeRepository emailVerificationCodeRepository,
        UserRepository userRepository,
        EmailSender emailSender,
        AccountRejoinCooldownService cooldownService,
        @Value("${app.email-verification.expiration-minutes:5}") long expirationMinutes,
        @Value("${app.email-verification.resend-seconds:60}") long resendSeconds,
        @Value("${app.email-verification.max-attempts:5}") int maxAttempts,
        @Value("${app.email-verification.signup-valid-minutes:30}") long signupValidMinutes
    ) {
        this.emailVerificationCodeRepository = emailVerificationCodeRepository;
        this.userRepository = userRepository;
        this.emailSender = emailSender;
        this.cooldownService = cooldownService;
        this.clock = Clock.systemDefaultZone();
        this.expirationMinutes = expirationMinutes;
        this.resendSeconds = resendSeconds;
        this.maxAttempts = maxAttempts;
        this.signupValidMinutes = signupValidMinutes;
    }

    @Transactional
    public EmailVerificationResponse sendSignupCode(EmailVerificationSendRequest request) {
        String email = normalizeEmail(request.email());
        cooldownService.assertEmailRegistrationAllowed(email);
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("이미 가입된 이메일입니다.");
        }

        LocalDateTime now = now();
        boolean resendBlocked = emailVerificationCodeRepository.existsByEmailAndPurposeAndCreatedAtAfter(
            email,
            EmailVerificationPurpose.SIGNUP,
            now.minusSeconds(resendSeconds)
        );
        if (resendBlocked) {
            throw new IllegalArgumentException("인증번호는 60초 후에 다시 요청할 수 있습니다.");
        }

        String code = createCode();
        sendOrLogCode(email, code, "회원가입 이메일 인증번호", "회원가입 이메일 인증번호는 ");
        emailVerificationCodeRepository.save(new EmailVerificationCode(
            email,
            TokenHashUtil.sha256(code),
            EmailVerificationPurpose.SIGNUP,
            now.plusMinutes(expirationMinutes)
        ));

        return new EmailVerificationResponse(false, "인증번호를 보냈어요. 5분 안에 입력해주세요.");
    }

    @Transactional
    public EmailVerificationResponse verifySignupCode(EmailVerificationVerifyRequest request) {
        verifyCode(request, EmailVerificationPurpose.SIGNUP);
        return new EmailVerificationResponse(true, "이메일 인증이 완료되었습니다.");
    }

    /**
     * The response is deliberately identical for every email address so a
     * password reset request cannot disclose whether an account exists.
     */
    @Transactional
    public EmailVerificationResponse sendPasswordResetCode(EmailVerificationSendRequest request) {
        String email = normalizeEmail(request.email());
        LocalDateTime now = now();
        User user = userRepository.findByEmail(email).orElse(null);

        if (!hasLocalPassword(user)) {
            throw new EmailVerificationException(
                "PASSWORD_RESET_EMAIL_INVALID",
                "입력한 이메일을 확인해주세요."
            );
        }

        boolean resendBlocked = emailVerificationCodeRepository.existsByEmailAndPurposeAndCreatedAtAfter(
            email,
            EmailVerificationPurpose.PASSWORD_RESET,
            now.minusSeconds(resendSeconds)
        );
        if (resendBlocked) {
            throw new EmailVerificationException(
                "EMAIL_VERIFICATION_RESEND_TOO_SOON",
                "잠시 후 다시 인증번호를 요청해주세요."
            );
        }

        emailVerificationCodeRepository
            .findAllByEmailAndPurposeAndUsedFalse(email, EmailVerificationPurpose.PASSWORD_RESET)
            .forEach(verificationCode -> verificationCode.markUsed(now));

        String code = createCode();
        sendOrLogCode(email, code, "비밀번호 재설정 인증번호", "비밀번호 재설정 인증번호는 ");
        emailVerificationCodeRepository.save(new EmailVerificationCode(
            email,
            TokenHashUtil.sha256(code),
            EmailVerificationPurpose.PASSWORD_RESET,
            now.plusMinutes(expirationMinutes)
        ));

        return new EmailVerificationResponse(false, "입력한 이메일로 인증번호 발송을 요청했습니다.");
    }

    @Transactional
    public EmailVerificationCode verifyPasswordResetCode(EmailVerificationVerifyRequest request) {
        return verifyCode(request, EmailVerificationPurpose.PASSWORD_RESET);
    }

    @Transactional
    public EmailVerificationCode getValidSignupVerification(String email) {
        EmailVerificationCode verificationCode = emailVerificationCodeRepository
            .findFirstByEmailAndPurposeAndVerifiedTrueAndUsedFalseOrderByVerifiedAtDesc(
                normalizeEmail(email),
                EmailVerificationPurpose.SIGNUP
            )
            .orElseThrow(() -> new IllegalArgumentException("이메일 인증을 완료해주세요."));

        if (verificationCode.isExpired(now())) {
            throw new IllegalArgumentException("인증번호가 만료되었습니다.");
        }
        return verificationCode;
    }

    @Transactional
    public void markUsed(EmailVerificationCode verificationCode) {
        verificationCode.markUsed(now());
    }

    @Transactional
    public void markLatestPasswordResetVerificationUsed(String email) {
        emailVerificationCodeRepository
            .findFirstByEmailAndPurposeAndVerifiedTrueAndUsedFalseOrderByVerifiedAtDesc(
                normalizeEmail(email),
                EmailVerificationPurpose.PASSWORD_RESET
            )
            .ifPresent(verificationCode -> verificationCode.markUsed(now()));
    }

    private EmailVerificationCode verifyCode(
        EmailVerificationVerifyRequest request,
        EmailVerificationPurpose purpose
    ) {
        String email = normalizeEmail(request.email());
        String code = request.code().trim();
        EmailVerificationCode verificationCode = emailVerificationCodeRepository
            .findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose)
            .orElseThrow(() -> verificationException(
                purpose,
                "PASSWORD_RESET_CODE_INVALID",
                "인증번호가 올바르지 않습니다."
            ));

        LocalDateTime now = now();
        if (verificationCode.isUsed()) {
            throw verificationException(
                purpose,
                "PASSWORD_RESET_CODE_INVALID",
                "인증번호가 올바르지 않습니다."
            );
        }
        if (verificationCode.isExpired(now)) {
            throw verificationException(
                purpose,
                "PASSWORD_RESET_CODE_EXPIRED",
                "인증번호가 만료되었습니다. 다시 발급해주세요."
            );
        }
        if (verificationCode.getAttemptCount() >= maxAttempts) {
            throw verificationException(
                purpose,
                "PASSWORD_RESET_CODE_ATTEMPTS_EXCEEDED",
                "인증번호 확인 횟수를 초과했습니다. 인증번호를 다시 받아주세요."
            );
        }
        if (!verificationCode.getCodeHash().equals(TokenHashUtil.sha256(code))) {
            verificationCode.incrementAttemptCount();
            throw verificationException(
                purpose,
                "PASSWORD_RESET_CODE_INVALID",
                "인증번호가 올바르지 않습니다."
            );
        }

        verificationCode.markVerified(now, purpose == EmailVerificationPurpose.SIGNUP ? signupValidMinutes : 0);
        return verificationCode;
    }

    private RuntimeException verificationException(
        EmailVerificationPurpose purpose,
        String passwordResetCode,
        String message
    ) {
        if (purpose == EmailVerificationPurpose.PASSWORD_RESET) {
            return new EmailVerificationException(passwordResetCode, message);
        }
        return new IllegalArgumentException(message);
    }

    private boolean hasLocalPassword(User user) {
        return user != null && user.getLoginType() == LoginType.LOCAL && StringUtils.hasText(user.getPassword());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private String createCode() {
        return String.format("%06d", secureRandom.nextInt(CODE_BOUND));
    }

    private void sendOrLogCode(String email, String code, String subjectSuffix, String bodyPrefix) {
        try {
            emailSender.send(new EmailMessage(
                email,
                "[BeautyShelf] " + subjectSuffix,
                "BeautyShelf " + bodyPrefix + code + "입니다. 5분 안에 입력해주세요."
            ));
        } catch (EmailDeliveryException exception) {
            throw new IllegalArgumentException("인증번호 발송에 실패했습니다. 잠시 후 다시 시도해주세요.");
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
