package com.beautyshelf.auth.email;

import com.beautyshelf.auth.recovery.TokenHashUtil;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class EmailVerificationService {
    private static final int CODE_BOUND = 1_000_000;

    private final EmailVerificationCodeRepository emailVerificationCodeRepository;
    private final EmailVerificationCodeVerifier codeVerifier;
    private final UserRepository userRepository;
    private final EmailSender emailSender;
    private final AccountRejoinCooldownService cooldownService;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final long expirationMinutes;
    private final long resendSeconds;
    private final int maxAttempts;
    private final long signupValidMinutes;

    @org.springframework.beans.factory.annotation.Autowired
    public EmailVerificationService(
        EmailVerificationCodeRepository emailVerificationCodeRepository,
        EmailVerificationCodeVerifier codeVerifier,
        UserRepository userRepository,
        EmailSender emailSender,
        AccountRejoinCooldownService cooldownService,
        Clock clock,
        @Value("${app.email-verification.expiration-minutes:5}") long expirationMinutes,
        @Value("${app.email-verification.resend-seconds:60}") long resendSeconds,
        @Value("${app.email-verification.max-attempts:5}") int maxAttempts,
        @Value("${app.email-verification.signup-valid-minutes:30}") long signupValidMinutes
    ) {
        this.emailVerificationCodeRepository = emailVerificationCodeRepository;
        this.codeVerifier = codeVerifier;
        this.userRepository = userRepository;
        this.emailSender = emailSender;
        this.cooldownService = cooldownService;
        this.clock = clock;
        this.expirationMinutes = expirationMinutes;
        this.resendSeconds = resendSeconds;
        this.maxAttempts = maxAttempts;
        this.signupValidMinutes = signupValidMinutes;
    }

    public EmailVerificationService(
        EmailVerificationCodeRepository emailVerificationCodeRepository,
        UserRepository userRepository,
        EmailSender emailSender,
        AccountRejoinCooldownService cooldownService,
        Clock clock,
        long expirationMinutes,
        long resendSeconds,
        int maxAttempts,
        long signupValidMinutes
    ) {
        this(emailVerificationCodeRepository, new EmailVerificationCodeVerifier(emailVerificationCodeRepository),
            userRepository, emailSender, cooldownService, clock, expirationMinutes, resendSeconds,
            maxAttempts, signupValidMinutes);
    }

    public EmailVerificationService(
        EmailVerificationCodeRepository emailVerificationCodeRepository,
        UserRepository userRepository,
        EmailSender emailSender,
        AccountRejoinCooldownService cooldownService,
        long expirationMinutes,
        long resendSeconds,
        int maxAttempts,
        long signupValidMinutes
    ) {
        this(emailVerificationCodeRepository, userRepository, emailSender, cooldownService,
            Clock.system(ZoneId.of("Asia/Seoul")), expirationMinutes, resendSeconds, maxAttempts, signupValidMinutes);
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
            resendNow().minusSeconds(resendSeconds)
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
            resendNow(),
            now.plusMinutes(expirationMinutes)
        ));

        return new EmailVerificationResponse(false, "인증번호를 보냈어요. 5분 안에 입력해주세요.");
    }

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
        EmailVerificationResponse publicResponse = new EmailVerificationResponse(
            false, "입력한 이메일이 등록된 계정이면 인증번호를 보냈습니다."
        );

        if (!hasLocalPassword(user)) {
            return publicResponse;
        }

        boolean resendBlocked = emailVerificationCodeRepository.existsByEmailAndPurposeAndCreatedAtAfter(
            email,
            EmailVerificationPurpose.PASSWORD_RESET,
            resendNow().minusSeconds(resendSeconds)
        );
        if (resendBlocked) {
            return publicResponse;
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
            resendNow(),
            now.plusMinutes(expirationMinutes)
        ));

        return publicResponse;
    }

    public EmailVerificationCode verifyPasswordResetCode(EmailVerificationVerifyRequest request) {
        return verifyCode(request, EmailVerificationPurpose.PASSWORD_RESET);
    }

    @Transactional
    public EmailVerificationResponse sendEmailLookupCode(String email) {
        String normalizedEmail = normalizeEmail(email);
        LocalDateTime current = now();
        if (emailVerificationCodeRepository.existsByEmailAndPurposeAndCreatedAtAfter(
            normalizedEmail, EmailVerificationPurpose.EMAIL_LOOKUP, resendNow().minusSeconds(resendSeconds)
        )) {
            throw new EmailVerificationException(
                "EMAIL_VERIFICATION_RESEND_TOO_SOON", "잠시 후 다시 인증번호를 요청해주세요."
            );
        }
        emailVerificationCodeRepository
            .findAllByEmailAndPurposeAndUsedFalse(normalizedEmail, EmailVerificationPurpose.EMAIL_LOOKUP)
            .forEach(verificationCode -> verificationCode.markUsed(current));
        String code = createCode();
        sendOrLogCode(normalizedEmail, code, "이메일 찾기 인증번호", "이메일 찾기 인증번호는 ");
        emailVerificationCodeRepository.save(new EmailVerificationCode(
            normalizedEmail, TokenHashUtil.sha256(code), EmailVerificationPurpose.EMAIL_LOOKUP,
            resendNow(), current.plusMinutes(expirationMinutes)
        ));
        return new EmailVerificationResponse(false, "등록된 이메일로 인증번호를 보냈습니다.");
    }

    public EmailVerificationCode verifyEmailLookupCode(String email, String code) {
        return verifyCode(new EmailVerificationVerifyRequest(email, code), EmailVerificationPurpose.EMAIL_LOOKUP);
    }

    @Transactional
    public void consumeEmailLookupVerification(String email, Long codeId) {
        EmailVerificationCode verificationCode = emailVerificationCodeRepository
            .findByIdAndEmailAndPurpose(codeId, normalizeEmail(email), EmailVerificationPurpose.EMAIL_LOOKUP)
            .orElseThrow(() -> new IllegalArgumentException("이메일 인증을 다시 진행해주세요."));
        if (!verificationCode.isVerified() || verificationCode.isUsed() || verificationCode.isExpired(now())) {
            throw new IllegalArgumentException("이메일 인증을 다시 진행해주세요.");
        }
        verificationCode.markUsed(now());
    }

    @Transactional
    public Long sendAccountLinkCode(String email) {
        String normalizedEmail = normalizeEmail(email);
        LocalDateTime current = now();
        if (emailVerificationCodeRepository.existsByEmailAndPurposeAndCreatedAtAfter(
            normalizedEmail, EmailVerificationPurpose.ACCOUNT_LINK, resendNow().minusSeconds(resendSeconds)
        )) {
            throw new EmailVerificationException(
                "EMAIL_VERIFICATION_RESEND_TOO_SOON", "잠시 후 다시 인증번호를 요청해주세요."
            );
        }

        String code = createCode();
        sendOrLogCode(normalizedEmail, code, "카카오 계정 연결 인증번호", "카카오 계정 연결 인증번호는 ");
        return emailVerificationCodeRepository.save(new EmailVerificationCode(
            normalizedEmail, TokenHashUtil.sha256(code), EmailVerificationPurpose.ACCOUNT_LINK, resendNow(),
            current.plusMinutes(expirationMinutes)
        )).getId();
    }

    public void verifyAccountLinkCode(String email, Long codeId, String code) {
        EmailVerificationCodeVerifier.VerificationResult result = codeVerifier.verifyAccountLinkCode(
            normalizeEmail(email), codeId, code.trim(), now(), maxAttempts
        );
        switch (result.status()) {
            case VERIFIED -> { return; }
            case INVALID -> throw new EmailVerificationException("ACCOUNT_LINK_CODE_INVALID", "인증번호가 올바르지 않습니다.");
            case EXPIRED -> throw new EmailVerificationException("ACCOUNT_LINK_CODE_EXPIRED", "인증번호가 만료되었습니다. 다시 발급해주세요.");
            case ATTEMPTS_EXCEEDED -> throw new EmailVerificationException(
                "ACCOUNT_LINK_CODE_ATTEMPTS_EXCEEDED", "인증번호 확인 횟수를 초과했습니다. 인증번호를 다시 받아주세요."
            );
        }
    }

    @Transactional
    public void consumeAccountLinkVerification(String email, Long codeId) {
        EmailVerificationCode verificationCode = emailVerificationCodeRepository
            .findByIdAndEmailAndPurpose(codeId, normalizeEmail(email), EmailVerificationPurpose.ACCOUNT_LINK)
            .orElseThrow(() -> new IllegalArgumentException("계정 연결 인증을 다시 진행해주세요."));
        if (!verificationCode.isVerified() || verificationCode.isUsed()) {
            throw new IllegalArgumentException("계정 연결 인증을 다시 진행해주세요.");
        }
        verificationCode.markUsed(now());
    }

    @Transactional
    public EmailVerificationCode getValidSignupVerification(String email) {
        EmailVerificationCode verificationCode = emailVerificationCodeRepository
            .findFirstByEmailAndPurposeAndVerifiedTrueAndUsedFalseOrderByVerifiedAtDesc(
                normalizeEmail(email),
                EmailVerificationPurpose.SIGNUP
            )
            .orElseThrow(() -> new IllegalArgumentException("이메일 인증을 완료해주세요."));

        if (!verificationCode.isSignupValid(now())) {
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
        EmailVerificationCodeVerifier.VerificationResult result = codeVerifier.verify(
            email, code, purpose, now(), maxAttempts, signupValidMinutes
        );
        return switch (result.status()) {
            case VERIFIED -> result.code();
            case INVALID -> throw verificationException(
                purpose, "인증번호가 올바르지 않습니다."
            );
            case EXPIRED -> throw verificationException(
                purpose, "인증번호가 만료되었습니다. 다시 발급해주세요."
            );
            case ATTEMPTS_EXCEEDED -> throw verificationException(
                purpose, "인증번호 확인 횟수를 초과했습니다. 인증번호를 다시 받아주세요."
            );
        };
    }

    private RuntimeException verificationException(
        EmailVerificationPurpose purpose,
        String message
    ) {
        if (purpose == EmailVerificationPurpose.PASSWORD_RESET) {
            return new EmailVerificationException(
                "PASSWORD_RESET_CODE_INVALID", "인증번호가 올바르지 않거나 만료되었습니다. 다시 발급해주세요."
            );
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

    private LocalDateTime resendNow() {
        return now().truncatedTo(ChronoUnit.SECONDS);
    }
}
