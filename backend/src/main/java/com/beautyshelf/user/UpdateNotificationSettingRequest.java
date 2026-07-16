package com.beautyshelf.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public record UpdateNotificationSettingRequest(
    @NotNull
    Boolean expiryAlertEnabled,

    @NotNull
    @Min(UserNotificationSetting.MIN_EXPIRY_ALERT_DAYS)
    @Max(UserNotificationSetting.MAX_EXPIRY_ALERT_DAYS)
    Integer expiryAlertDays,

    @NotNull
    LocalTime alertTime,

    @NotNull
    Boolean expiredAlertEnabled,

    @NotNull
    Boolean chatbotAlertEnabled
) {
}
