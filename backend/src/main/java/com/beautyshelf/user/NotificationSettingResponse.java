package com.beautyshelf.user;

public record NotificationSettingResponse(
    boolean expiryAlertEnabled,
    int expiryAlertDays,
    boolean expiredAlertEnabled,
    boolean chatbotAlertEnabled
) {

    public static NotificationSettingResponse from(UserNotificationSetting setting) {
        return new NotificationSettingResponse(
            setting.isExpiryAlertEnabled(),
            setting.getExpiryAlertDays(),
            setting.isExpiredAlertEnabled(),
            setting.isChatbotAlertEnabled()
        );
    }
}
