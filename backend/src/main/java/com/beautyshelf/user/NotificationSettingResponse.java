package com.beautyshelf.user;

import java.time.LocalTime;

public record NotificationSettingResponse(
    boolean expiryAlertEnabled,
    LocalTime alertTime,
    boolean expiredAlertEnabled,
    boolean chatbotAlertEnabled
) {

    public static NotificationSettingResponse from(UserNotificationSetting setting) {
        return new NotificationSettingResponse(
            setting.isExpiryAlertEnabled(),
            setting.getAlertTime(),
            setting.isExpiredAlertEnabled(),
            setting.isChatbotAlertEnabled()
        );
    }
}
