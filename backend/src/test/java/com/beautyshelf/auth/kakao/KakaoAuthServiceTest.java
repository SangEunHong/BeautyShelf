package com.beautyshelf.auth.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.LoginResponse;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.social.SocialAccount;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.util.Optional;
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
            "https://kauth.kakao.com"
        );
    }

    @Test
    public void getLoginUrlContainsClientIdAndRedirectUri() {
        KakaoLoginUrlResponse response = kakaoAuthService.getLoginUrl();

        assertThat(response.authorizationUrl()).contains("client_id=kakao-rest-key");
        assertThat(response.authorizationUrl()).contains("redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fauth%2Fkakao%2Fcallback");
    }

    @Test
    public void loginWithCodeCreatesNewKakaoUserAndIssuesJwt() {
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo("12345", "new@example.com", "Kakao New"));
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "12345"))
            .thenReturn(Optional.empty());
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), 10L));
        when(socialAccountRepository.save(any(SocialAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtTokenProvider.createToken(10L, "new@example.com")).thenReturn("jwt");

        LoginResponse response = kakaoAuthService.loginWithCode("code");

        assertThat(response.accessToken()).isEqualTo("jwt");
        assertThat(response.user().email()).isEqualTo("new@example.com");
        verify(userRepository).save(any(User.class));
        verify(socialAccountRepository).save(any(SocialAccount.class));
    }

    @Test
    public void loginWithCodeUsesExistingSocialAccount() {
        User user = withId(new User("linked@example.com", "pw", "Linked", LoginType.LOCAL), 20L);
        SocialAccount socialAccount = new SocialAccount(user, SocialProvider.KAKAO, "999", "linked@example.com");
        when(socialAccountRepository.findByProviderAndProviderUserId(SocialProvider.KAKAO, "999"))
            .thenReturn(Optional.of(socialAccount));
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo("999", "linked@example.com", "Linked"));
        when(jwtTokenProvider.createToken(20L, "linked@example.com")).thenReturn("jwt-existing");

        LoginResponse response = kakaoAuthService.loginWithCode("code");

        assertThat(response.accessToken()).isEqualTo("jwt-existing");
        assertThat(response.user().email()).isEqualTo("linked@example.com");
    }

    @Test
    public void linkConnectsKakaoAccountToLocalUser() {
        User user = withId(new User("local@example.com", "pw", "Local", LoginType.LOCAL), 30L);
        when(socialAccountRepository.existsByUserIdAndProvider(30L, SocialProvider.KAKAO)).thenReturn(false);
        when(userRepository.findById(30L)).thenReturn(Optional.of(user));
        when(kakaoOAuthClient.requestToken("code", "http://localhost:5173/auth/kakao/callback"))
            .thenReturn(new KakaoTokenResponse("kakao-token", "bearer", 3600L, null));
        when(kakaoOAuthClient.requestUserInfo("kakao-token"))
            .thenReturn(new KakaoUserInfo("777", "local@example.com", "Local"));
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

    private User withId(User user, Long id) {
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
