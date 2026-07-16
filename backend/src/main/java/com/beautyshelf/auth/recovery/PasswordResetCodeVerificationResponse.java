package com.beautyshelf.auth.recovery;

public record PasswordResetCodeVerificationResponse(
    boolean verified,
    String resetToken
) {
}
