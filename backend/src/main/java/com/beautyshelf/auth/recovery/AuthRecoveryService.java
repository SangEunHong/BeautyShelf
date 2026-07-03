package com.beautyshelf.auth.recovery;

import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthRecoveryService {

    private static final String FIND_ID_SUCCESS_MESSAGE = "가입된 이메일을 확인했습니다.";
    private static final String FIND_ID_EMPTY_MESSAGE = "입력한 정보와 일치하는 계정이 있으면 이메일을 안내합니다.";
    private static final String PASSWORD_RESET_REQUEST_MESSAGE = "비밀번호 재설정 안내를 확인해주세요.";
    private static final String PASSWORD_RESET_CONFIRM_MESSAGE = "비밀번호가 변경되었습니다.";
    private static final int RESET_TOKEN_BYTES = 32;
    private static final int RESET_TOKEN_EXPIRATION_MINUTES = 30;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String webAppUrl;

    public AuthRecoveryService(
        UserRepository userRepository,
        PasswordResetTokenRepository passwordResetTokenRepository,
        PasswordEncoder passwordEncoder,
        Environment environment,
        Clock clock,
        @Value("${app.web.app-url:http://localhost:5173}") String webAppUrl
    ) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.clock = clock;
        this.webAppUrl = webAppUrl;
    }

    @Transactional(readOnly = true)
    public FindIdResponse findId(FindIdRequest request) {
        List<String> maskedEmails = userRepository.findAllByNickname(request.nickname().trim())
            .stream()
            .map(User::getEmail)
            .map(EmailMaskingUtil::mask)
            .toList();

        String message = maskedEmails.isEmpty() ? FIND_ID_EMPTY_MESSAGE : FIND_ID_SUCCESS_MESSAGE;
        return new FindIdResponse(maskedEmails, message);
    }

    @Transactional
    public PasswordResetResponse requestPasswordReset(PasswordResetRequest request) {
        String email = request.email().trim().toLowerCase();
        return userRepository.findByEmail(email)
            .map(this::createPasswordResetTokenResponse)
            .orElseGet(() -> PasswordResetResponse.messageOnly(PASSWORD_RESET_REQUEST_MESSAGE));
    }

    @Transactional
    public PasswordResetResponse confirmPasswordReset(PasswordResetConfirmRequest request) {
        if (!request.newPassword().equals(request.newPasswordConfirm())) {
            throw new IllegalArgumentException("New password and confirmation do not match.");
        }

        String tokenHash = TokenHashUtil.sha256(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new IllegalArgumentException("Invalid password reset token."));

        LocalDateTime now = LocalDateTime.now(clock);
        if (resetToken.isUsed()) {
            throw new IllegalArgumentException("Password reset token was already used.");
        }
        if (resetToken.isExpired(now)) {
            throw new IllegalArgumentException("Password reset token has expired.");
        }

        resetToken.getUser().updatePassword(passwordEncoder.encode(request.newPassword()));
        resetToken.markUsed(now);
        return PasswordResetResponse.messageOnly(PASSWORD_RESET_CONFIRM_MESSAGE);
    }

    private PasswordResetResponse createPasswordResetTokenResponse(User user) {
        LocalDateTime now = LocalDateTime.now(clock);
        invalidateUnusedTokens(user, now);

        String rawToken = generateRawToken();
        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            TokenHashUtil.sha256(rawToken),
            now.plusMinutes(RESET_TOKEN_EXPIRATION_MINUTES)
        );
        passwordResetTokenRepository.save(resetToken);

        String devResetUrl = shouldExposeDevResetUrl() ? buildDevResetUrl(rawToken) : null;
        return new PasswordResetResponse(PASSWORD_RESET_REQUEST_MESSAGE, devResetUrl);
    }

    private void invalidateUnusedTokens(User user, LocalDateTime now) {
        passwordResetTokenRepository.findAllByUserIdAndUsedFalse(user.getId())
            .forEach(token -> token.markUsed(now));
    }

    private String generateRawToken() {
        byte[] bytes = new byte[RESET_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private boolean shouldExposeDevResetUrl() {
        return Arrays.stream(environment.getActiveProfiles())
            .anyMatch(profile -> profile.equals("local") || profile.equals("dev"));
    }

    private String buildDevResetUrl(String rawToken) {
        String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        return webAppUrl + "/reset-password?token=" + encodedToken;
    }
}
