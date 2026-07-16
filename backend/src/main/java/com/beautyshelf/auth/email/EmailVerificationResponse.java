package com.beautyshelf.auth.email;

public record EmailVerificationResponse(
    boolean verified,
    String message
) {
}
