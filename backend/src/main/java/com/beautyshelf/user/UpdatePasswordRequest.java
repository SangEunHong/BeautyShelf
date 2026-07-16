package com.beautyshelf.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdatePasswordRequest(
    @NotBlank(message = "Current password is required.")
    String currentPassword,

    @NotBlank(message = "New password is required.")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters.")
    @Pattern(regexp = ".*[^A-Za-z0-9].*", message = "Password must contain at least one special character.")
    String newPassword,

    @NotBlank(message = "New password confirmation is required.")
    String newPasswordConfirm
) {
}
