package com.beautyshelf.user;

import com.beautyshelf.auth.DuplicateNicknameException;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class UserProfileService {

    private final UserRepository userRepository;
    private final UserNotificationSettingRepository notificationSettingRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final KakaoChatbotUserRepository kakaoChatbotUserRepository;
    private final PasswordEncoder passwordEncoder;

    public UserProfileService(
        UserRepository userRepository,
        UserNotificationSettingRepository notificationSettingRepository,
        SocialAccountRepository socialAccountRepository,
        KakaoChatbotUserRepository kakaoChatbotUserRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.notificationSettingRepository = notificationSettingRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.kakaoChatbotUserRepository = kakaoChatbotUserRepository;
        this.passwordEncoder = passwordEncoder;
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
        if (!nickname.equals(user.getNickname()) && userRepository.existsByNicknameAndIdNot(nickname, userId)) {
            throw new DuplicateNicknameException();
        }
        user.updateNickname(nickname);
        try {
            userRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException exception) {
            throw new DuplicateNicknameException();
        }
        UserNotificationSetting setting = getOrCreateNotificationSetting(user);
        return UserProfileResponse.of(
            user,
            isKakaoLinked(user),
            isChatbotLinked(user),
            setting
        );
    }

    @Transactional(readOnly = true)
    public VerifyCurrentPasswordResponse verifyCurrentPassword(
        Long userId,
        VerifyCurrentPasswordRequest request
    ) {
        User user = getLocalPasswordUser(userId);
        verifyCurrentPassword(user, request.currentPassword());
        return new VerifyCurrentPasswordResponse(true);
    }

    @Transactional
    public void updatePassword(Long userId, UpdatePasswordRequest request) {
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new BadCredentialsException("Authenticated user was not found."));
        if (user.getLoginType() != LoginType.LOCAL || !StringUtils.hasText(user.getPassword())) {
            throw new IllegalArgumentException("Kakao accounts do not use a separate password.");
        }
        verifyCurrentPassword(user, request.currentPassword());

        if (!request.newPassword().equals(request.newPasswordConfirm())) {
            throw new IllegalArgumentException("New password and confirmation do not match.");
        }
        validateNewPassword(request.newPassword());
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new IllegalArgumentException("New password must be different from the current password.");
        }

        user.updatePassword(passwordEncoder.encode(request.newPassword()));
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
            request.alertTime(),
            request.expiredAlertEnabled(),
            request.chatbotAlertEnabled()
        );
        return NotificationSettingResponse.from(setting);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new BadCredentialsException("Authenticated user was not found."));
    }

    private User getLocalPasswordUser(Long userId) {
        User user = getUser(userId);
        if (user.getLoginType() != LoginType.LOCAL || !StringUtils.hasText(user.getPassword())) {
            throw new IllegalArgumentException("Kakao accounts do not use a separate password.");
        }
        return user;
    }

    private void verifyCurrentPassword(User user, String currentPassword) {
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BadCredentialsException("Invalid current password.");
        }
    }

    private void validateNewPassword(String newPassword) {
        if (newPassword.length() < 8 || newPassword.length() > 100 || !newPassword.matches(".*[^A-Za-z0-9].*")) {
            throw new IllegalArgumentException("Password must be at least 8 characters and include a special character.");
        }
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
