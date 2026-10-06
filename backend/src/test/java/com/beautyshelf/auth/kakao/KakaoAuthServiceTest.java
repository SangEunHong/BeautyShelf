package com.beautyshelf.auth.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.LoginResponse;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.security.AccountStatusException;
import com.beautyshelf.social.SocialAccount;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.util.Optional;
import java.time.Clock;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

public class KakaoAuthServiceTest {

    private final KakaoOAuthClient kakaoOAuthClient = mock(KakaoOAuthClient.class);
    private final SocialAccountRepository socialAccountRepository = mock(SocialAccountRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
    private final AccountRejoinCooldownService cooldownService = mock(AccountRejoinCooldownService.class);
    private final KakaoAccountLinkAttemptRepository linkAttemptRepository = mock(KakaoAccountLinkAttemptRepository.class);
    private final EmailVerificationService emailVerificationService = mock(EmailVerificationService.class);

    private KakaoAuthService kakaoAuthService;

    @BeforeEach
    void setUp() {
        kakaoAuthService = new KakaoAuthService(
            kakaoOAuthClient,
            socialAccountRepository,
            userRepository,
            passwordEncoder,
            jwtTokenProvider,
            "kakao-rest-key",
            "http://localhost:5173/auth/kakao/callback",
            "https://kauth.kakao.com",
            cooldownService,
            linkAttemptRepository,
            emailVerificationService,
            Clock.system(ZoneId.of("Asia/Seoul")),
            10
        );
    }

    @Test
    public void getLoginUrlContainsClientIdAndRedirectUri() {
        KakaoLoginUrlResponse response = kakaoAuthService.getLoginUrl();

        assertThat(response.authorizationUrl()).contains("client_id=kakao-rest-key");
        assertThat(response.authorizationUrl()).contains("redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fauth%2Fkakao%2Fcallback");
        assertThat(response.state()).matches("[0-9a-f]{64}");
        assertThat(java.net.URI.create(response.authorizationUrl()).getRawQuery())
            .contains("state=" + java.net.URLEncoder.encode(response.state(), java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    public void eachLoginAttemptGetsANewState() {
        KakaoLoginUrlResponse first = kakaoAuthService.getLoginUrl();
        KakaoLoginUrlResponse second = kakaoAuthService.getLoginUrl();

        assertThat(second.state()).isNotEqualTo(first.state());
        assertThat(second.authorizationUrl()).contains("state=" + second.state());
    }

    @Test
    public void loginWithCodeCreatesNewKakaoUserAndIssuesJwt() {
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo("12345", "new@example.com", "Kakao New", true, true));
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "12345"))
            .thenReturn(Optional.empty());
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 10L));
        when(socialAccountRepository.save(any(SocialAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtTokenProvider.createToken(10L, "new@example.com", 0L)).thenReturn("jwt");

        LoginResponse response = kakaoAuthService.loginWithCode("code").login();

        assertThat(response.accessToken()).isEqualTo("jwt");
        assertThat(response.user().email()).isEqualTo("new@example.com");
        assertThat(response.user().role().name()).isEqualTo("USER");
        assertThat(response.user().status().name()).isEqualTo("ACTIVE");
        verify(userRepository).save(any(User.class));
        verify(socialAccountRepository).save(any(SocialAccount.class));
    }

    @Test
    public void newKakaoUserWithTakenNicknameGetsUniqueFallbackWithoutChangingLoginFlow() {
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo("12345", "new@example.com", "Taken", true, true));
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "12345"))
            .thenReturn(Optional.empty());
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(userRepository.existsByNickname("Taken")).thenReturn(true);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 10L));
        when(socialAccountRepository.save(any(SocialAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtTokenProvider.createToken(10L, "new@example.com", 0L)).thenReturn("jwt");

        LoginResponse response = kakaoAuthService.loginWithCode("code").login();

        assertThat(response.accessToken()).isEqualTo("jwt");
        assertThat(response.user().nickname()).startsWith("Kakao User ").isNotEqualTo("Taken");
    }

    @Test
    public void loginWithCodeUsesExistingSocialAccount() {
        User user = withId(new User("linked@example.com", "pw", "Linked", LoginType.LOCAL), 20L);
        user.updatePassword("new-hash");
        SocialAccount socialAccount = new SocialAccount(user, SocialProvider.KAKAO, "999", "linked@example.com");
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "999"))
            .thenReturn(Optional.of(socialAccount));
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo("999", "linked@example.com", "Linked", true, true));
        when(jwtTokenProvider.createToken(20L, "linked@example.com", 1L)).thenReturn("jwt-existing");

        LoginResponse response = kakaoAuthService.loginWithCode("code").login();

        assertThat(response.accessToken()).isEqualTo("jwt-existing");
        assertThat(response.user().email()).isEqualTo("linked@example.com");
        verify(jwtTokenProvider).createToken(20L, "linked@example.com", 1L);
    }

    @Test
    public void linkConnectsKakaoAccountToLocalUser() {
        User user = withId(new User("local@example.com", "pw", "Local", LoginType.LOCAL), 30L);
        when(socialAccountRepository.existsByUserIdAndProvider(30L, SocialProvider.KAKAO)).thenReturn(false);
        when(userRepository.findById(30L)).thenReturn(Optional.of(user));
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo("777", "local@example.com", "Local", true, true));
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "777"))
            .thenReturn(Optional.empty());
        when(socialAccountRepository.save(any(SocialAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        KakaoStatusResponse response = kakaoAuthService.link(30L, "code");

        assertThat(response.linked()).isTrue();
        assertThat(response.providerUserId()).isEqualTo("777");
    }

    @Test
    public void unlinkDeletesKakaoConnection() {
        when(socialAccountRepository.existsByUserIdAndProvider(40L, SocialProvider.KAKAO)).thenReturn(true);

        kakaoAuthService.unlink(40L);

        verify(socialAccountRepository).deleteByUserIdAndProvider(40L, SocialProvider.KAKAO);
    }

    @Test
    public void suspendedExistingKakaoUserCannotLogin() {
        User user = withId(new User("suspended@example.com", "pw", "Suspended", LoginType.KAKAO), 50L);
        user.suspend("reason");
        SocialAccount socialAccount = new SocialAccount(user, SocialProvider.KAKAO, "suspended-id", "suspended@example.com");
        mockKakaoIdentity("suspended-id", "suspended@example.com", "Suspended");
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "suspended-id"))
            .thenReturn(Optional.of(socialAccount));

        assertThatThrownBy(() -> kakaoAuthService.loginWithCode("code"))
            .isInstanceOfSatisfying(AccountStatusException.class,
                exception -> assertThat(exception.getCode()).isEqualTo("ACCOUNT_SUSPENDED"));
        verify(jwtTokenProvider, never()).createToken(any(), anyString(), anyLong());
    }

    @Test
    public void withdrawnExistingKakaoUserCannotLogin() {
        User user = withId(new User("withdrawn@example.com", "pw", "Withdrawn", LoginType.KAKAO), 60L);
        user.withdraw();
        SocialAccount socialAccount = new SocialAccount(user, SocialProvider.KAKAO, "withdrawn-id", "withdrawn@example.com");
        mockKakaoIdentity("withdrawn-id", "withdrawn@example.com", "Withdrawn");
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "withdrawn-id"))
            .thenReturn(Optional.of(socialAccount));

        assertThatThrownBy(() -> kakaoAuthService.loginWithCode("code"))
            .isInstanceOfSatisfying(AccountStatusException.class,
                exception -> assertThat(exception.getCode()).isEqualTo("ACCOUNT_WITHDRAWN"));
        verify(jwtTokenProvider, never()).createToken(any(), anyString(), anyLong());
    }

    @Test
    public void withdrawnEmailUserIsNotRecreatedOrLinkedDuringKakaoLogin() {
        User user = withId(new User("withdrawn@example.com", "pw", "Withdrawn", LoginType.LOCAL), 70L);
        user.withdraw();
        mockKakaoIdentity("new-provider-id", "withdrawn@example.com", "Withdrawn");
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "new-provider-id"))
            .thenReturn(Optional.empty());
        when(userRepository.findByEmail("withdrawn@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> kakaoAuthService.loginWithCode("code"))
            .isInstanceOf(AccountStatusException.class);
        verify(userRepository, never()).save(any(User.class));
        verify(socialAccountRepository, never()).save(any(SocialAccount.class));
    }

    private void mockKakaoIdentity(String providerUserId, String email, String nickname) {
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo(providerUserId, email, nickname, true, true));
    }

    private User withId(User user, Long id) {
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
