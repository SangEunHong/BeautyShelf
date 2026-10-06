package com.beautyshelf.auth.kakao;

import com.beautyshelf.auth.LoginResponse;
import com.beautyshelf.auth.email.EmailVerificationResponse;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.auth.recovery.EmailMaskingUtil;
import com.beautyshelf.auth.recovery.TokenHashUtil;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.security.AccountStatusPolicy;
import com.beautyshelf.social.SocialAccount;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserResponse;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class KakaoAuthService {

    private final KakaoOAuthClient kakaoOAuthClient;
    private final SocialAccountRepository socialAccountRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final String restApiKey;
    private final String redirectUri;
    private final String authBaseUrl;
    private final AccountRejoinCooldownService cooldownService;
    private final KakaoAccountLinkAttemptRepository linkAttemptRepository;
    private final EmailVerificationService emailVerificationService;
    private final Clock clock;
    private final long linkAttemptValidMinutes;
    private final SecureRandom secureRandom = new SecureRandom();

    public KakaoAuthService(
        KakaoOAuthClient kakaoOAuthClient,
        SocialAccountRepository socialAccountRepository,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtTokenProvider jwtTokenProvider,
        @Value("${app.kakao.rest-api-key}") String restApiKey,
        @Value("${app.kakao.redirect-uri}") String redirectUri,
        @Value("${app.kakao.auth-base-url}") String authBaseUrl,
        AccountRejoinCooldownService cooldownService,
        KakaoAccountLinkAttemptRepository linkAttemptRepository,
        EmailVerificationService emailVerificationService,
        Clock clock,
        @Value("${app.kakao.account-link-valid-minutes:10}") long linkAttemptValidMinutes
    ) {
        this.kakaoOAuthClient = kakaoOAuthClient;
        this.socialAccountRepository = socialAccountRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.restApiKey = restApiKey;
        this.redirectUri = redirectUri;
        this.authBaseUrl = authBaseUrl;
        this.cooldownService = cooldownService;
        this.linkAttemptRepository = linkAttemptRepository;
        this.emailVerificationService = emailVerificationService;
        this.clock = clock;
        this.linkAttemptValidMinutes = linkAttemptValidMinutes;
    }

    public KakaoLoginUrlResponse getLoginUrl() {
        if (!StringUtils.hasText(restApiKey)) {
            throw new IllegalStateException("KAKAO_REST_API_KEY is required.");
        }

        String encodedRedirectUri = URLEncoder.encode(redirectUri, StandardCharsets.UTF_8);
        byte[] stateBytes = new byte[32];
        secureRandom.nextBytes(stateBytes);
        String state = HexFormat.of().formatHex(stateBytes);
        String authorizationUrl = authBaseUrl
            + "/oauth/authorize?response_type=code"
            + "&client_id=" + restApiKey
            + "&redirect_uri=" + encodedRedirectUri
            + "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8);

        return new KakaoLoginUrlResponse(authorizationUrl, state);
    }

    @Transactional
    public KakaoCallbackResponse loginWithCode(String code) {
        KakaoUserInfo kakaoUserInfo = getKakaoUserInfo(code);
        SocialAccount socialAccount = socialAccountRepository
            .findByProviderAndProviderUserId(SocialProvider.KAKAO, kakaoUserInfo.providerUserId())
            .orElse(null);
        if (socialAccount != null) {
            return KakaoCallbackResponse.authenticated(createLoginResponse(socialAccount.getUser()));
        }

        String trustedEmail = trustedEmail(kakaoUserInfo);
        if (trustedEmail != null) {
            User existingUser = userRepository.findByEmail(trustedEmail).orElse(null);
            if (existingUser != null) {
                AccountStatusPolicy.requireActive(existingUser);
                cooldownService.assertKakaoRegistrationAllowed(kakaoUserInfo.providerUserId(), trustedEmail);
                return createAccountLinkAttempt(existingUser, kakaoUserInfo.providerUserId());
            }
        }

        return KakaoCallbackResponse.authenticated(createLoginResponse(createSocialAccount(kakaoUserInfo, trustedEmail).getUser()));
    }

    @Transactional
    public EmailVerificationResponse sendAccountLinkCode(String token) {
        KakaoAccountLinkAttempt attempt = requireActiveAttempt(token);
        AccountStatusPolicy.requireActive(attempt.getUser());
        Long verificationCodeId = emailVerificationService.sendAccountLinkCode(attempt.getUser().getEmail());
        attempt.setVerificationCodeId(verificationCodeId);
        return new EmailVerificationResponse(false, "기존 계정 이메일로 인증번호를 보냈어요.");
    }

    @Transactional
    public EmailVerificationResponse verifyAccountLinkCode(String token, String code) {
        KakaoAccountLinkAttempt attempt = requireActiveAttempt(token);
        if (attempt.getVerificationCodeId() == null) {
            throw new IllegalArgumentException("먼저 인증번호를 요청해주세요.");
        }
        emailVerificationService.verifyAccountLinkCode(
            attempt.getUser().getEmail(), attempt.getVerificationCodeId(), code
        );
        attempt.markEmailVerified(now());
        return new EmailVerificationResponse(true, "기존 계정 확인이 완료되었습니다.");
    }

    @Transactional
    public LoginResponse completeAccountLink(String token) {
        KakaoAccountLinkAttempt attempt = requireActiveAttempt(token);
        if (!attempt.isEmailVerified() || attempt.getVerificationCodeId() == null) {
            throw new IllegalArgumentException("계정 연결 전에 이메일 인증을 완료해주세요.");
        }
        User user = userRepository.findByIdForUpdate(attempt.getUser().getId())
            .orElseThrow(() -> new IllegalArgumentException("계정 연결을 다시 시작해주세요."));
        AccountStatusPolicy.requireActive(user);
        if (socialAccountRepository.existsByUserIdAndProvider(user.getId(), SocialProvider.KAKAO)
            || socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, attempt.getProviderUserId()).isPresent()) {
            throw new IllegalArgumentException("이미 연결된 카카오 계정입니다.");
        }
        cooldownService.assertKakaoRegistrationAllowed(attempt.getProviderUserId(), user.getEmail());
        emailVerificationService.consumeAccountLinkVerification(user.getEmail(), attempt.getVerificationCodeId());
        try {
            socialAccountRepository.saveAndFlush(new SocialAccount(
                user, SocialProvider.KAKAO, attempt.getProviderUserId(), user.getEmail()
            ));
        } catch (DataIntegrityViolationException exception) {
            throw new IllegalArgumentException("이미 연결된 카카오 계정입니다.");
        }
        attempt.consume(now());
        return createLoginResponse(user);
    }

    @Transactional
    public KakaoStatusResponse link(Long userId, String code) {
        if (socialAccountRepository.existsByUserIdAndProvider(userId, SocialProvider.KAKAO)) {
            throw new IllegalArgumentException("Kakao account is already linked.");
        }

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new BadCredentialsException("Authenticated user was not found."));
        AccountStatusPolicy.requireActive(user);
        KakaoUserInfo kakaoUserInfo = getKakaoUserInfo(code);
        socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, kakaoUserInfo.providerUserId())
            .ifPresent(account -> {
                throw new IllegalArgumentException("This Kakao account is already linked to another user.");
            });
        cooldownService.assertKakaoRegistrationAllowed(kakaoUserInfo.providerUserId(), kakaoUserInfo.email());

        SocialAccount socialAccount = socialAccountRepository.save(new SocialAccount(
            user,
            SocialProvider.KAKAO,
            kakaoUserInfo.providerUserId(),
            normalizeEmail(kakaoUserInfo.email())
        ));

        return new KakaoStatusResponse(true, socialAccount.getProviderUserId(), socialAccount.getEmail());
    }

    @Transactional
    public void unlink(Long userId) {
        if (!socialAccountRepository.existsByUserIdAndProvider(userId, SocialProvider.KAKAO)) {
            return;
        }

        socialAccountRepository.deleteByUserIdAndProvider(userId, SocialProvider.KAKAO);
    }

    @Transactional(readOnly = true)
    public KakaoStatusResponse getStatus(Long userId) {
        return socialAccountRepository.findByUserIdAndProvider(userId, SocialProvider.KAKAO)
            .map(account -> new KakaoStatusResponse(true, account.getProviderUserId(), account.getEmail()))
            .orElseGet(() -> new KakaoStatusResponse(false, null, null));
    }

    private KakaoUserInfo getKakaoUserInfo(String code) {
        KakaoTokenResponse tokenResponse = kakaoOAuthClient.requestToken(code, redirectUri);
        if (tokenResponse == null || !StringUtils.hasText(tokenResponse.accessToken())) {
            throw new IllegalArgumentException("Kakao access token was not issued.");
        }

        return kakaoOAuthClient.requestUserInfo(tokenResponse.accessToken());
    }

    private SocialAccount createSocialAccount(KakaoUserInfo kakaoUserInfo, String email) {
        cooldownService.assertKakaoRegistrationAllowed(kakaoUserInfo.providerUserId(), email);
        String accountEmail = StringUtils.hasText(email)
            ? email
            : "kakao-" + kakaoUserInfo.providerUserId() + "@kakao.local";
        if (userRepository.existsByEmail(accountEmail)) {
            throw new IllegalArgumentException("이 계정은 자동으로 연결할 수 없습니다. 기존 계정으로 로그인해주세요.");
        }
        User user = createKakaoUser(kakaoUserInfo, accountEmail);

        return socialAccountRepository.save(new SocialAccount(
            user,
            SocialProvider.KAKAO,
            kakaoUserInfo.providerUserId(),
            email
        ));
    }

    private User createKakaoUser(KakaoUserInfo kakaoUserInfo, String email) {
        String nickname = StringUtils.hasText(kakaoUserInfo.nickname()) ? kakaoUserInfo.nickname().trim() : "Kakao User";
        if (nickname.length() > 100 || userRepository.existsByNickname(nickname)) {
            boolean available = false;
            for (int attempt = 0; attempt < 5; attempt++) {
                nickname = "Kakao User " + UUID.randomUUID();
                if (!userRepository.existsByNickname(nickname)) {
                    available = true;
                    break;
                }
            }
            if (!available) {
                throw new IllegalStateException("A unique Kakao nickname could not be allocated.");
            }
        }
        return userRepository.save(new User(
            email,
            passwordEncoder.encode(UUID.randomUUID().toString()),
            nickname,
            LoginType.KAKAO
        ));
    }

    private LoginResponse createLoginResponse(User user) {
        AccountStatusPolicy.requireActive(user);
        String accessToken = jwtTokenProvider.createToken(user.getId(), user.getEmail(), user.getAuthVersion());
        return new LoginResponse(accessToken, "Bearer", UserResponse.from(user));
    }

    private String normalizeEmail(String email) {
        return StringUtils.hasText(email) ? email.trim().toLowerCase() : null;
    }

    private String trustedEmail(KakaoUserInfo info) {
        return info.emailValid() && info.emailVerified() ? normalizeEmail(info.email()) : null;
    }

    private KakaoCallbackResponse createAccountLinkAttempt(User user, String providerUserId) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        LocalDateTime current = now();
        linkAttemptRepository.save(new KakaoAccountLinkAttempt(
            TokenHashUtil.sha256(token), user, providerUserId, current, current.plusMinutes(linkAttemptValidMinutes)
        ));
        return KakaoCallbackResponse.linkRequired(token, EmailMaskingUtil.mask(user.getEmail()));
    }

    private KakaoAccountLinkAttempt requireActiveAttempt(String token) {
        KakaoAccountLinkAttempt attempt = linkAttemptRepository.findByTokenHashForUpdate(TokenHashUtil.sha256(token))
            .orElseThrow(() -> new IllegalArgumentException("계정 연결 요청이 유효하지 않습니다. 카카오 로그인을 다시 진행해주세요."));
        if (!attempt.isActive(now())) {
            throw new IllegalArgumentException("계정 연결 시간이 만료되었습니다. 카카오 로그인을 다시 진행해주세요.");
        }
        return attempt;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
