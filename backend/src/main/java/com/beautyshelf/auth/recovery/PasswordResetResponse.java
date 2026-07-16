package com.beautyshelf.auth.recovery;

public record PasswordResetResponse(String message) {

    public static PasswordResetResponse messageOnly(String message) {
        return new PasswordResetResponse(message);
    }
}
