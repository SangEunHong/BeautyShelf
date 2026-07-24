package com.beautyshelf.auth.kakao;

import com.beautyshelf.auth.LoginResponse;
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
import java.util.UUID;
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

    public KakaoAuthService(
        KakaoOAuthClient kakaoOAuthClient,
        SocialAccountRepository socialAccountRepository,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtTokenProvider jwtTokenProvider,
        @Value("${app.kakao.rest-api-key}") String restApiKey,
        @Value("${app.kakao.redirect-uri}") String redirectUri,
        @Value("${app.kakao.auth-base-url}") String authBaseUrl,
        AccountRejoinCooldownService cooldownService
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
    }

    public KakaoLoginUrlResponse getLoginUrl() {
        if (!StringUtils.hasText(restApiKey)) {
            throw new IllegalStateException("KAKAO_REST_API_KEY is required.");
        }

        String encodedRedirectUri = URLEncoder.encode(redirectUri, StandardCharsets.UTF_8);
        String authorizationUrl = authBaseUrl
            + "/oauth/authorize?response_type=code"
            + "&client_id=" + restApiKey
            + "&redirect_uri=" + encodedRedirectUri;

        return new KakaoLoginUrlResponse(authorizationUrl);
    }

    @Transactional
    public LoginResponse loginWithCode(String code) {
        KakaoUserInfo kakaoUserInfo = getKakaoUserInfo(code);
        SocialAccount socialAccount = socialAccountRepository
            .findByProviderAndProviderUserId(SocialProvider.KAKAO, kakaoUserInfo.providerUserId())
            .orElseGet(() -> createSocialAccount(kakaoUserInfo));

        return createLoginResponse(socialAccount.getUser());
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

    private SocialAccount createSocialAccount(KakaoUserInfo kakaoUserInfo) {
        String email = normalizeEmail(kakaoUserInfo.email());
        cooldownService.assertKakaoRegistrationAllowed(kakaoUserInfo.providerUserId(), email);
        String accountEmail = StringUtils.hasText(email)
            ? email
            : "kakao-" + kakaoUserInfo.providerUserId() + "@kakao.local";
        User user = userRepository.findByEmail(accountEmail)
            .orElseGet(() -> createKakaoUser(kakaoUserInfo, accountEmail));

        AccountStatusPolicy.requireActive(user);

        return socialAccountRepository.save(new SocialAccount(
            user,
            SocialProvider.KAKAO,
            kakaoUserInfo.providerUserId(),
            email
        ));
    }

    private User createKakaoUser(KakaoUserInfo kakaoUserInfo, String email) {
        String nickname = StringUtils.hasText(kakaoUserInfo.nickname()) ? kakaoUserInfo.nickname().trim() : "Kakao User";
        return userRepository.save(new User(
            email,
            passwordEncoder.encode(UUID.randomUUID().toString()),
            nickname,
            LoginType.KAKAO
        ));
    }

    private LoginResponse createLoginResponse(User user) {
        AccountStatusPolicy.requireActive(user);
        String accessToken = jwtTokenProvider.createToken(user.getId(), user.getEmail());
        return new LoginResponse(accessToken, "Bearer", UserResponse.from(user));
    }

    private String normalizeEmail(String email) {
        return StringUtils.hasText(email) ? email.trim().toLowerCase() : null;
    }
}
