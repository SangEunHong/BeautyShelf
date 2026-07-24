package com.beautyshelf.user;

import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public record UpdateNotificationSettingRequest(
    @NotNull
    Boolean expiryAlertEnabled,

    @NotNull
    LocalTime alertTime,

    @NotNull
    Boolean expiredAlertEnabled,

    @NotNull
    Boolean chatbotAlertEnabled
) {
}
