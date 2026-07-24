package com.beautyshelf.config;

import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserRole;
import com.beautyshelf.user.UserStatus;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern SPECIAL_CHARACTER_PATTERN = Pattern.compile(".*[^A-Za-z0-9].*");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String email;
    private final String password;
    private final String nickname;

    public AdminBootstrapRunner(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        @Value("${app.admin.bootstrap.enabled:false}") boolean enabled,
        @Value("${app.admin.bootstrap.email:}") String email,
        @Value("${app.admin.bootstrap.password:}") String password,
        @Value("${app.admin.bootstrap.nickname:BeautyShelf Admin}") String nickname
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.email = email;
        this.password = password;
        this.nickname = nickname;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }

        String normalizedEmail = normalizeAndValidateEmail(email);
        String normalizedNickname = normalizeAndValidateNickname(nickname);
        validatePassword(password);

        userRepository.findByEmail(normalizedEmail).ifPresentOrElse(existingUser -> {
            if (existingUser.getRole() == UserRole.ADMIN && existingUser.getStatus() == UserStatus.ACTIVE) {
                log.info("Admin bootstrap skipped because an active administrator already exists.");
                return;
            }
            throw new IllegalStateException(
                "Admin bootstrap conflicts with an existing account. Existing users are never promoted or restored automatically."
            );
        }, () -> {
            User admin = User.createAdmin(
                normalizedEmail,
                passwordEncoder.encode(password),
                normalizedNickname
            );
            userRepository.save(admin);
            log.info("Admin bootstrap created an active administrator. Disable ADMIN_BOOTSTRAP_ENABLED now.");
        });
    }

    private String normalizeAndValidateEmail(String value) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("ADMIN_EMAIL is required when admin bootstrap is enabled.");
        }

        String normalized = value.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalStateException("ADMIN_EMAIL must be a valid email address.");
        }
        return normalized;
    }

    private String normalizeAndValidateNickname(String value) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("ADMIN_NICKNAME is required when admin bootstrap is enabled.");
        }

        String normalized = value.trim();
        if (normalized.length() > 100) {
            throw new IllegalStateException("ADMIN_NICKNAME must be 100 characters or fewer.");
        }
        return normalized;
    }

    private void validatePassword(String value) {
        if (!StringUtils.hasText(value) || value.length() < 8 || value.length() > 100) {
            throw new IllegalStateException("ADMIN_PASSWORD must be between 8 and 100 characters.");
        }
        if (!SPECIAL_CHARACTER_PATTERN.matcher(value).matches()) {
            throw new IllegalStateException("ADMIN_PASSWORD must contain at least one special character.");
        }
    }
}
