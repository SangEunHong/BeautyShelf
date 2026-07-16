package com.beautyshelf.user;

import jakarta.validation.constraints.NotBlank;

public record VerifyCurrentPasswordRequest(
    @NotBlank(message = "Current password is required.")
    String currentPassword
) {
}
