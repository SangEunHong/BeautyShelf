package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.email.EmailVerificationCode;
import com.beautyshelf.auth.email.EmailVerificationService;
import com.beautyshelf.security.AccountStatusException;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.Gender;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserRole;
import com.beautyshelf.user.UserStatus;
import com.beautyshelf.withdrawal.AccountRejoinCooldownService;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AuthServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
    private final EmailVerificationService emailVerificationService = mock(EmailVerificationService.class);
    private final AccountRejoinCooldownService cooldownService = mock(AccountRejoinCooldownService.class);
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
            userRepository,
            passwordEncoder,
            jwtTokenProvider,
            emailVerificationService,
            cooldownService
        );
    }

    @Test
    void signupAlwaysCreatesActiveUserRole() {
        SignupRequest request = new SignupRequest(
            "user@example.com",
            "password!",
            "Example Name",
            Gender.FEMALE,
            "User",
            true,
            true,
            false
        );
        EmailVerificationCode verificationCode = mock(EmailVerificationCode.class);
        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
        when(emailVerificationService.getValidSignupVerification("user@example.com"))
            .thenReturn(verificationCode);
        when(passwordEncoder.encode("password!")).thenReturn("encoded");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        authService.signup(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Example Name");
        assertThat(captor.getValue().getGender()).isEqualTo(Gender.FEMALE);
        assertThat(captor.getValue().getRole()).isEqualTo(UserRole.USER);
        assertThat(captor.getValue().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(Arrays.stream(SignupRequest.class.getRecordComponents()).map(component -> component.getName()))
            .doesNotContain("role", "status");
        assertThat(Arrays.stream(com.beautyshelf.user.UserResponse.class.getRecordComponents())
            .map(component -> component.getName()))
            .contains("role", "status")
            .doesNotContain("password", "passwordHash", "statusReason");
    }

    @Test
    void signupRejectsDuplicateNicknameBeforeConsumingEmailVerification() {
        SignupRequest request = new SignupRequest("user@example.com", "password!", "Beauty",
            Gender.FEMALE, "Taken", true, true, false);
        when(userRepository.existsByNickname("Taken")).thenReturn(true);

        assertThatThrownBy(() -> authService.signup(request))
            .isInstanceOf(DuplicateNicknameException.class);
        verify(emailVerificationService, never()).getValidSignupVerification(any());
    }

    @Test
    void activeUserCanLogin() {
        User user = user(1L);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password!", "encoded")).thenReturn(true);
        when(jwtTokenProvider.createToken(1L, "user@example.com", 0L)).thenReturn("token");

        LoginResponse response = authService.login(new LoginRequest("user@example.com", "password!"));

        assertThat(response.accessToken()).isEqualTo("token");
        assertThat(response.user().role()).isEqualTo(UserRole.USER);
        assertThat(response.user().status()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void unknownEmailStillPerformsPasswordComparisonBeforeGenericFailure() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("missing@example.com", "password!")))
            .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class)
            .hasMessage("Invalid email or password.");
        verify(passwordEncoder).matches(org.mockito.ArgumentMatchers.eq("password!"),
            org.mockito.ArgumentMatchers.nullable(String.class));
        verify(jwtTokenProvider, never()).createToken(any(), any(), anyLong());
    }

    @Test
    void suspendedUserCannotLogin() {
        User user = user(1L);
        user.suspend("reason");
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password!", "encoded")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "password!")))
            .isInstanceOfSatisfying(AccountStatusException.class, exception -> {
                assertThat(exception.getCode()).isEqualTo("ACCOUNT_SUSPENDED");
                assertThat(exception.getMessage()).isEqualTo("이용이 제한된 계정입니다.");
            });
    }

    @Test
    void withdrawnUserCannotLogin() {
        User user = user(1L);
        user.withdraw();
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password!", "encoded")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "password!")))
            .isInstanceOfSatisfying(AccountStatusException.class, exception -> {
                assertThat(exception.getCode()).isEqualTo("ACCOUNT_WITHDRAWN");
                assertThat(exception.getMessage()).isEqualTo("탈퇴한 계정입니다.");
            });
    }

    @Test
    void logoutIncrementsVersionAndNewLoginUsesIt() {
        User user = user(1L);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password!", "encoded")).thenReturn(true);

        authService.logout(1L);
        authService.login(new LoginRequest("user@example.com", "password!"));

        assertThat(user.getAuthVersion()).isEqualTo(1L);
        verify(jwtTokenProvider).createToken(1L, "user@example.com", 1L);
    }

    @Test
    void repeatedLogoutTransitionsHaveDistinctVersions() {
        User user = user(1L);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));

        authService.logout(1L);
        authService.logout(1L);

        assertThat(user.getAuthVersion()).isEqualTo(2L);
    }

    private User user(Long id) {
        User user = new User("user@example.com", "encoded", "User", LoginType.LOCAL);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
