package com.beautyshelf.user;

import java.time.LocalTime;

public record NotificationSettingResponse(
    boolean expiryAlertEnabled,
    int expiryAlertDays,
    LocalTime alertTime,
    boolean expiredAlertEnabled,
    boolean chatbotAlertEnabled
) {

    public static NotificationSettingResponse from(UserNotificationSetting setting) {
        return new NotificationSettingResponse(
            setting.isExpiryAlertEnabled(),
            setting.getExpiryAlertDays(),
            setting.getAlertTime(),
            setting.isExpiredAlertEnabled(),
            setting.isChatbotAlertEnabled()
        );
    }
}
