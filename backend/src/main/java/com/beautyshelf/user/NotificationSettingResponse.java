package com.beautyshelf.user;

import java.time.LocalTime;

public record NotificationSettingResponse(
    LocalTime alertTime,
    boolean expiredAlertEnabled
) {

    public static NotificationSettingResponse from(UserNotificationSetting setting) {
        return new NotificationSettingResponse(
            setting.getAlertTime(),
            setting.isExpiredAlertEnabled()
        );
    }
}
