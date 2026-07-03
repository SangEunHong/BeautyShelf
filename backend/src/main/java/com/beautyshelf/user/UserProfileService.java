package com.beautyshelf.user;

import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileService {

    private final UserRepository userRepository;
    private final UserNotificationSettingRepository notificationSettingRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final KakaoChatbotUserRepository kakaoChatbotUserRepository;

    public UserProfileService(
        UserRepository userRepository,
        UserNotificationSettingRepository notificationSettingRepository,
        SocialAccountRepository socialAccountRepository,
        KakaoChatbotUserRepository kakaoChatbotUserRepository
    ) {
        this.userRepository = userRepository;
        this.notificationSettingRepository = notificationSettingRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.kakaoChatbotUserRepository = kakaoChatbotUserRepository;
    }

    @Transactional
    public UserProfileResponse getProfile(Long userId) {
        User user = getUser(userId);
        UserNotificationSetting setting = getOrCreateNotificationSetting(user);
        return UserProfileResponse.of(
            user,
            isKakaoLinked(user),
            isChatbotLinked(user),
            setting
        );
    }

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateUserProfileRequest request) {
        User user = getUser(userId);
        String nickname = request.nickname().trim();
        validateNickname(nickname);
        user.updateNickname(nickname);
        UserNotificationSetting setting = getOrCreateNotificationSetting(user);
        return UserProfileResponse.of(
            user,
            isKakaoLinked(user),
            isChatbotLinked(user),
            setting
        );
    }

    @Transactional
    public NotificationSettingResponse getNotificationSetting(Long userId) {
        return NotificationSettingResponse.from(getOrCreateNotificationSetting(getUser(userId)));
    }

    @Transactional
    public NotificationSettingResponse updateNotificationSetting(
        Long userId,
        UpdateNotificationSettingRequest request
    ) {
        UserNotificationSetting setting = getOrCreateNotificationSetting(getUser(userId));
        setting.update(
            request.expiryAlertEnabled(),
            request.expiryAlertDays(),
            request.expiredAlertEnabled(),
            request.chatbotAlertEnabled()
        );
        return NotificationSettingResponse.from(setting);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new BadCredentialsException("Authenticated user was not found."));
    }

    private void validateNickname(String nickname) {
        if (nickname.length() < 2 || nickname.length() > 30) {
            throw new IllegalArgumentException("nickname must be between 2 and 30 characters.");
        }
    }

    private UserNotificationSetting getOrCreateNotificationSetting(User user) {
        return notificationSettingRepository.findByUserId(user.getId())
            .orElseGet(() -> notificationSettingRepository.save(new UserNotificationSetting(user)));
    }

    private boolean isKakaoLinked(User user) {
        return user.getLoginType() == LoginType.KAKAO
            || socialAccountRepository.existsByUserIdAndProvider(user.getId(), SocialProvider.KAKAO);
    }

    private boolean isChatbotLinked(User user) {
        return kakaoChatbotUserRepository.existsByUserIdAndActiveTrue(user.getId());
    }
}
