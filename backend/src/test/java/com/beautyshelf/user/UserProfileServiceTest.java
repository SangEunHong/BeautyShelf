package com.beautyshelf.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

public class UserProfileServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserNotificationSettingRepository notificationSettingRepository =
        mock(UserNotificationSettingRepository.class);
    private final SocialAccountRepository socialAccountRepository = mock(SocialAccountRepository.class);
    private final KakaoChatbotUserRepository kakaoChatbotUserRepository = mock(KakaoChatbotUserRepository.class);
    private final UserProfileService userProfileService = new UserProfileService(
        userRepository,
        notificationSettingRepository,
        socialAccountRepository,
        kakaoChatbotUserRepository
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
        assertThat(response.notificationSetting().expiryAlertEnabled()).isTrue();
        assertThat(response.notificationSetting().expiryAlertDays()).isEqualTo(30);
        assertThat(response.notificationSetting().expiredAlertEnabled()).isTrue();
        assertThat(response.notificationSetting().chatbotAlertEnabled()).isFalse();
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
    public void updateNotificationSettingRejectsOutOfRangeExpiryAlertDays() {
        User user = user(1L, "beauty@example.com", "상은", LoginType.LOCAL);
        UserNotificationSetting setting = new UserNotificationSetting(user);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(notificationSettingRepository.findByUserId(1L)).thenReturn(Optional.of(setting));

        assertThatThrownBy(() -> userProfileService.updateNotificationSetting(
            1L,
            new UpdateNotificationSettingRequest(true, 366, true, false)
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("expiryAlertDays");
    }

    private User user(Long id, String email, String nickname, LoginType loginType) {
        User user = new User(email, "password", nickname, loginType);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
