package com.beautyshelf.auth.recovery;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordResetConfirmRequest(
    @NotBlank
    @JsonAlias("token")
    String resetToken,

    @NotBlank
    @Size(min = 8, max = 100)
    @Pattern(regexp = ".*[^A-Za-z0-9].*", message = "Password must contain at least one special character.")
    String newPassword,

    @NotBlank
    String newPasswordConfirm
) {
}
