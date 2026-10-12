package com.beautyshelf.user;

import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public record UpdateNotificationSettingRequest(
    @NotNull
    LocalTime alertTime,

    @NotNull
    Boolean expiredAlertEnabled
) {
}
