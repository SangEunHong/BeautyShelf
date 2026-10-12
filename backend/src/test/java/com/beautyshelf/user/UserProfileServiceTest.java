package com.beautyshelf.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.auth.DuplicateNicknameException;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import java.util.Optional;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

public class UserProfileServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserNotificationSettingRepository notificationSettingRepository =
        mock(UserNotificationSettingRepository.class);
    private final SocialAccountRepository socialAccountRepository = mock(SocialAccountRepository.class);
    private final KakaoChatbotUserRepository kakaoChatbotUserRepository = mock(KakaoChatbotUserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final UserProfileService userProfileService = new UserProfileService(
        userRepository,
        notificationSettingRepository,
        socialAccountRepository,
        kakaoChatbotUserRepository,
        passwordEncoder
    );

    @Test
    public void getProfileCreatesDefaultNotificationSettingWhenMissing() {
        User user = user(1L, "beauty@example.com", "상은", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(notificationSettingRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(notificationSettingRepository.save(any(UserNotificationSetting.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        UserProfileResponse response = userProfileService.getProfile(1L);

        assertThat(response.userId()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("beauty@example.com");
        assertThat(response.kakaoLinked()).isFalse();
        assertThat(response.chatbotLinked()).isFalse();
        assertThat(response.notificationSetting().expiredAlertEnabled()).isTrue();
        assertThat(response.notificationSetting().alertTime()).isEqualTo(LocalTime.of(7, 0));
        verify(notificationSettingRepository).save(any(UserNotificationSetting.class));
    }

    @Test
    public void getProfileReturnsLinkedStatuses() {
        User user = user(1L, "kakao@example.com", "상은", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(notificationSettingRepository.findByUserId(1L))
            .thenReturn(Optional.of(new UserNotificationSetting(user)));
        when(socialAccountRepository.existsByUserIdAndProvider(1L, SocialProvider.KAKAO)).thenReturn(true);
        when(kakaoChatbotUserRepository.existsByUserIdAndActiveTrue(1L)).thenReturn(true);

        UserProfileResponse response = userProfileService.getProfile(1L);

        assertThat(response.kakaoLinked()).isTrue();
        assertThat(response.chatbotLinked()).isTrue();
    }

    @Test
    public void updateProfileTrimsNickname() {
        User user = user(1L, "beauty@example.com", "old", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(notificationSettingRepository.findByUserId(1L))
            .thenReturn(Optional.of(new UserNotificationSetting(user)));

        UserProfileResponse response = userProfileService.updateProfile(
            1L,
            new UpdateUserProfileRequest(" 새닉네임 ")
        );

        assertThat(response.nickname()).isEqualTo("새닉네임");
    }

    @Test
    public void updateProfileRejectsTrimmedShortNickname() {
        User user = user(1L, "beauty@example.com", "old", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userProfileService.updateProfile(
            1L,
            new UpdateUserProfileRequest(" a ")
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("nickname");
    }

    @Test
    public void updateProfileAllowsUnchangedLegacyShortNickname() {
        User user = user(1L, "beauty@example.com", "홍", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(notificationSettingRepository.findByUserId(1L))
            .thenReturn(Optional.of(new UserNotificationSetting(user)));

        UserProfileResponse response = userProfileService.updateProfile(
            1L, new UpdateUserProfileRequest(" 홍 ")
        );

        assertThat(response.nickname()).isEqualTo("홍");
        verify(userRepository, never()).existsByNicknameAndIdNot(any(), any());
        verify(userRepository, never()).flush();
    }

    @Test
    public void updateProfileRejectsAnotherUsersNickname() {
        User user = user(1L, "beauty@example.com", "old", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.existsByNicknameAndIdNot("taken", 1L)).thenReturn(true);

        assertThatThrownBy(() -> userProfileService.updateProfile(
            1L, new UpdateUserProfileRequest("taken")
        )).isInstanceOf(DuplicateNicknameException.class);
        assertThat(user.getNickname()).isEqualTo("old");
    }

    @Test
    public void updateProfileMapsUniqueConstraintRaceToDuplicateNickname() {
        User user = user(1L, "beauty@example.com", "old", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        doThrow(new DataIntegrityViolationException("unique constraint"))
            .when(userRepository).flush();

        assertThatThrownBy(() -> userProfileService.updateProfile(
            1L, new UpdateUserProfileRequest("new")
        )).isInstanceOf(DuplicateNicknameException.class);
    }

    @Test
    public void updateNotificationSettingPreservesUserChoiceAndTime() {
        User user = user(1L, "beauty@example.com", "상은", LoginType.LOCAL);
        UserNotificationSetting setting = new UserNotificationSetting(user);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(notificationSettingRepository.findByUserId(1L)).thenReturn(Optional.of(setting));

        UserProfileService service = userProfileService;
        service.updateNotificationSetting(
            1L,
            new UpdateNotificationSettingRequest(LocalTime.of(11, 59), false)
        );

        assertThat(setting.isExpiredAlertEnabled()).isFalse();
        assertThat(setting.getAlertTime()).isEqualTo(LocalTime.of(11, 59));
    }

    @Test
    public void verifyCurrentPasswordReturnsVerifiedForMatchingLocalPassword() {
        User user = user(1L, "beauty@example.com", "name", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "password")).thenReturn(true);

        VerifyCurrentPasswordResponse response = userProfileService.verifyCurrentPassword(
            1L,
            new VerifyCurrentPasswordRequest("current-password")
        );

        assertThat(response.verified()).isTrue();
    }

    @Test
    public void verifyCurrentPasswordRejectsWrongPassword() {
        User user = user(1L, "beauty@example.com", "name", LoginType.LOCAL);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "password")).thenReturn(false);

        assertThatThrownBy(() -> userProfileService.verifyCurrentPassword(
            1L,
            new VerifyCurrentPasswordRequest("wrong-password")
        )).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    public void updatePasswordRejectsKakaoOnlyUser() {
        User user = user(1L, "kakao@example.com", "name", LoginType.KAKAO);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userProfileService.updatePassword(
            1L,
            new UpdatePasswordRequest("current-password", "new-password!", "new-password!")
        )).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Kakao");
    }

    @Test
    public void updatePasswordRejectsSamePassword() {
        User user = user(1L, "beauty@example.com", "name", LoginType.LOCAL);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "password")).thenReturn(true);
        when(passwordEncoder.matches("current-password", "password")).thenReturn(true);

        assertThatThrownBy(() -> userProfileService.updatePassword(
            1L,
            new UpdatePasswordRequest("current-password", "current-password", "current-password")
        )).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("different");
    }

    @Test
    public void updatePasswordRejectsPasswordWithoutSpecialCharacter() {
        User user = user(1L, "beauty@example.com", "name", LoginType.LOCAL);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "password")).thenReturn(true);

        assertThatThrownBy(() -> userProfileService.updatePassword(
            1L,
            new UpdatePasswordRequest("current-password", "newpassword", "newpassword")
        )).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("special character");
    }

    @Test
    public void updatePasswordRejectsDifferentConfirmation() {
        User user = user(1L, "beauty@example.com", "name", LoginType.LOCAL);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "password")).thenReturn(true);

        assertThatThrownBy(() -> userProfileService.updatePassword(
            1L,
            new UpdatePasswordRequest("current-password", "new-password!", "different-password!")
        )).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("confirmation");
    }

    @Test
    public void updatePasswordEncodesNewPasswordAfterVerifyingCurrentPassword() {
        User user = user(1L, "beauty@example.com", "name", LoginType.LOCAL);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "password")).thenReturn(true);
        when(passwordEncoder.matches("new-password!", "password")).thenReturn(false);
        when(passwordEncoder.encode("new-password!")).thenReturn("new-encoded-password");

        userProfileService.updatePassword(
            1L,
            new UpdatePasswordRequest("current-password", "new-password!", "new-password!")
        );

        assertThat(user.getPassword()).isEqualTo("new-encoded-password");
        assertThat(user.getAuthVersion()).isEqualTo(1L);
    }

    private User user(Long id, String email, String nickname, LoginType loginType) {
        User user = new User(email, "password", nickname, loginType);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
