package com.beautyshelf.auth.recovery;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PasswordResetResponse(
    String message,
    String devResetUrl
) {

    public static PasswordResetResponse messageOnly(String message) {
        return new PasswordResetResponse(message, null);
    }
}
