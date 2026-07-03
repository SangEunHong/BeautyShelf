package com.beautyshelf.user;

public record UserProfileResponse(
    Long userId,
    String email,
    String nickname,
    LoginType loginType,
    boolean kakaoLinked,
    boolean chatbotLinked,
    NotificationSettingResponse notificationSetting
) {

    public static UserProfileResponse of(
        User user,
        boolean kakaoLinked,
        boolean chatbotLinked,
        UserNotificationSetting notificationSetting
    ) {
        return new UserProfileResponse(
            user.getId(),
            user.getEmail(),
            user.getNickname(),
            user.getLoginType(),
            kakaoLinked,
            chatbotLinked,
            NotificationSettingResponse.from(notificationSetting)
        );
    }
}
