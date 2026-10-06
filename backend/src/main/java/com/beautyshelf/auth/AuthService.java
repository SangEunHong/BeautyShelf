package com.beautyshelf.auth;

import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.security.AccountStatusPolicy;
import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserResponse;
import org.springframework.dao.DataIntegrityViolationException;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailVerificationService emailVerificationService;
    private final AccountRejoinCooldownService cooldownService;
    private final String dummyPasswordHash;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtTokenProvider jwtTokenProvider,
        EmailVerificationService emailVerificationService,
        AccountRejoinCooldownService cooldownService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.emailVerificationService = emailVerificationService;
        this.cooldownService = cooldownService;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public UserResponse signup(SignupRequest request) {
        validateRequiredAgreements(request);

        String email = request.email().trim().toLowerCase();
        cooldownService.assertEmailRegistrationAllowed(email);
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException(email);
        }
        String nickname = request.nickname().trim();
        if (userRepository.existsByNickname(nickname)) {
            throw new DuplicateNicknameException();
        }
        EmailVerificationCode verificationCode = emailVerificationService.getValidSignupVerification(email);

        LocalDateTime agreedAt = LocalDateTime.now();
        boolean marketingAgreed = Boolean.TRUE.equals(request.marketingAgreed());
        User user = new User(
            email,
            passwordEncoder.encode(request.password()),
            nickname,
            LoginType.LOCAL,
            true,
            true,
            marketingAgreed,
            agreedAt,
            agreedAt,
            marketingAgreed ? agreedAt : null
        );

        user.setSignupPersonalInfo(request.name().trim(), request.gender());

        User savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new SignupConflictException();
        }
        emailVerificationService.markUsed(verificationCode);

        return UserResponse.from(savedUser);
    }

    private void validateRequiredAgreements(SignupRequest request) {
        if (!Boolean.TRUE.equals(request.termsAgreed())) {
            throw new IllegalArgumentException("이용약관에 동의해주세요.");
        }
        if (!Boolean.TRUE.equals(request.privacyAgreed())) {
            throw new IllegalArgumentException("개인정보 처리방침에 동의해주세요.");
        }
    }

    @Transactional(readOnly = true)
    public NicknameAvailabilityResponse checkNickname(String nickname) {
        if (nickname == null || nickname.trim().length() < 2 || nickname.trim().length() > 30) {
            throw new IllegalArgumentException("닉네임은 2자 이상 30자 이하로 입력해주세요.");
        }
        return new NicknameAvailabilityResponse(!userRepository.existsByNickname(nickname.trim()));
    }

    @Transactional
    public UserResponse agreeTerms(Long userId, TermsAgreementRequest request) {
        if (!Boolean.TRUE.equals(request.termsAgreed())) {
            throw new IllegalArgumentException("이용약관에 동의해주세요.");
        }
        if (!Boolean.TRUE.equals(request.privacyAgreed())) {
            throw new IllegalArgumentException("개인정보 처리방침에 동의해주세요.");
        }

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new BadCredentialsException("Authenticated user was not found."));
        user.updateTermsAgreement(Boolean.TRUE.equals(request.marketingAgreed()));

        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new BadCredentialsException("Invalid email or password.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BadCredentialsException("Invalid email or password.");
        }

        AccountStatusPolicy.requireActive(user);

        String accessToken = jwtTokenProvider.createToken(user.getId(), user.getEmail(), user.getAuthVersion());
        return new LoginResponse(accessToken, "Bearer", UserResponse.from(user));
    }

    @Transactional
    public void logout(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new BadCredentialsException("Authenticated user was not found."));
        AccountStatusPolicy.requireActive(user);
        user.revokeTokens();
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new BadCredentialsException("Authenticated user was not found."));

        return UserResponse.from(user);
    }
}
