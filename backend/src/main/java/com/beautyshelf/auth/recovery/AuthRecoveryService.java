package com.beautyshelf.auth.recovery;

import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationResponse;
import com.beautyshelf.auth.email.EmailVerificationSendRequest;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.email.EmailVerificationVerifyRequest;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserStatus;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AuthRecoveryService {

    private static final String FIND_ID_SUCCESS_MESSAGE = "가입된 이메일을 확인했습니다.";
    private static final String FIND_ID_EMPTY_MESSAGE = "입력한 정보와 일치하는 계정이 없으면 이메일을 안내합니다.";
    private static final String PASSWORD_RESET_CODE_SEND_MESSAGE = "입력한 이메일로 인증번호 발송을 요청했습니다.";
    private static final String PASSWORD_RESET_CONFIRM_MESSAGE = "비밀번호가 변경되었습니다. 새 비밀번호로 로그인해주세요.";
    private static final int RESET_TOKEN_BYTES = 32;
    private static final int RESET_TOKEN_EXPIRATION_MINUTES = 30;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationService emailVerificationService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthRecoveryService(
        UserRepository userRepository,
        PasswordResetTokenRepository passwordResetTokenRepository,
        EmailVerificationService emailVerificationService,
        PasswordEncoder passwordEncoder,
        Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.emailVerificationService = emailVerificationService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public FindIdResponse findId(FindIdRequest request) {
        List<String> maskedEmails = userRepository.findAllByNameAndNickname(request.name().trim(), request.nickname().trim())
            .stream()
            .filter(user -> user.getStatus() == UserStatus.ACTIVE)
            .map(User::getEmail)
            .map(EmailMaskingUtil::mask)
            .toList();

        String message = maskedEmails.isEmpty() ? FIND_ID_EMPTY_MESSAGE : FIND_ID_SUCCESS_MESSAGE;
        return new FindIdResponse(maskedEmails, message);
    }

    @Transactional
    public EmailVerificationResponse sendEmailLookupCode(FindIdRequest request) {
        User user = findEmailLookupUser(request);
        return emailVerificationService.sendEmailLookupCode(user.getEmail());
    }

    @Transactional
    public EmailLookupVerifiedResponse verifyEmailLookupCode(EmailLookupVerifyRequest request) {
        User user = findEmailLookupUser(new FindIdRequest(request.name(), request.nickname()));
        EmailVerificationCode verified = emailVerificationService.verifyEmailLookupCode(user.getEmail(), request.code());
        emailVerificationService.consumeEmailLookupVerification(user.getEmail(), verified.getId());
        return new EmailLookupVerifiedResponse(user.getEmail());
    }

    private User findEmailLookupUser(FindIdRequest request) {
        List<User> users = userRepository.findAllByNameAndNickname(request.name().trim(), request.nickname().trim())
            .stream().filter(user -> user.getStatus() == UserStatus.ACTIVE).toList();
        if (users.size() != 1) {
            throw new IllegalArgumentException("일치하는 회원 정보를 찾을 수 없습니다.");
        }
        return users.get(0);
    }

    /** Kept for clients that have not moved to the code endpoint yet. */
    @Transactional
    public PasswordResetResponse requestPasswordReset(PasswordResetRequest request) {
        emailVerificationService.sendPasswordResetCode(new EmailVerificationSendRequest(request.email()));
        return PasswordResetResponse.messageOnly(PASSWORD_RESET_CODE_SEND_MESSAGE);
    }

    @Transactional
    public EmailVerificationResponse sendPasswordResetCode(EmailVerificationSendRequest request) {
        return emailVerificationService.sendPasswordResetCode(request);
    }

    @Transactional
    public PasswordResetCodeVerificationResponse verifyPasswordResetCode(EmailVerificationVerifyRequest request) {
        EmailVerificationCode verificationCode = emailVerificationService.verifyPasswordResetCode(request);
        User user = userRepository.findByEmail(verificationCode.getEmail())
            .filter(this::hasLocalPassword)
            .orElseThrow(() -> new IllegalArgumentException("인증번호가 올바르지 않습니다."));

        return new PasswordResetCodeVerificationResponse(true, createResetToken(user));
    }

    @Transactional
    public PasswordResetResponse confirmPasswordReset(PasswordResetConfirmRequest request) {
        if (!request.newPassword().equals(request.newPasswordConfirm())) {
            throw new IllegalArgumentException("새 비밀번호가 일치하지 않습니다.");
        }
        validateNewPassword(request.newPassword());

        PasswordResetToken resetToken = passwordResetTokenRepository
            .findByTokenHash(TokenHashUtil.sha256(request.resetToken().trim()))
            .orElseThrow(() -> new IllegalArgumentException("비밀번호 재설정 요청이 올바르지 않습니다."));

        LocalDateTime now = LocalDateTime.now(clock);
        if (resetToken.isUsed()) {
            throw new IllegalArgumentException("이미 사용된 비밀번호 재설정 요청입니다.");
        }
        if (resetToken.isExpired(now)) {
            throw new IllegalArgumentException("비밀번호 재설정 시간이 만료되었습니다. 다시 인증해주세요.");
        }
        User user = userRepository.findByIdForUpdate(resetToken.getUser().getId())
            .orElseThrow(() -> new IllegalArgumentException("비밀번호 재설정 요청이 올바르지 않습니다."));
        if (!hasLocalPassword(user)) {
            throw new IllegalArgumentException("비밀번호 재설정을 사용할 수 없는 계정입니다.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new IllegalArgumentException("이전과 다른 비밀번호를 입력해주세요.");
        }

        user.updatePassword(passwordEncoder.encode(request.newPassword()));
        resetToken.markUsed(now);
        emailVerificationService.markLatestPasswordResetVerificationUsed(user.getEmail());
        return PasswordResetResponse.messageOnly(PASSWORD_RESET_CONFIRM_MESSAGE);
    }

    private String createResetToken(User user) {
        LocalDateTime now = LocalDateTime.now(clock);
        invalidateUnusedTokens(user, now);

        String rawToken = generateRawToken();
        passwordResetTokenRepository.save(new PasswordResetToken(
            user,
            TokenHashUtil.sha256(rawToken),
            now.plusMinutes(RESET_TOKEN_EXPIRATION_MINUTES)
        ));
        return rawToken;
    }

    private void invalidateUnusedTokens(User user, LocalDateTime now) {
        passwordResetTokenRepository.findAllByUserIdAndUsedFalse(user.getId())
            .forEach(token -> token.markUsed(now));
    }

    private boolean hasLocalPassword(User user) {
        return user != null && user.getLoginType() == LoginType.LOCAL && StringUtils.hasText(user.getPassword());
    }

    private void validateNewPassword(String password) {
        if (password.length() < 8 || password.length() > 100 || !password.matches(".*[^A-Za-z0-9].*")) {
            throw new IllegalArgumentException("비밀번호는 8자 이상, 특수문자를 포함해야 합니다.");
        }
    }

    private String generateRawToken() {
        byte[] bytes = new byte[RESET_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
