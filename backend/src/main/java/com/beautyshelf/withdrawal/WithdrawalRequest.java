package com.beautyshelf.withdrawal;

import jakarta.validation.constraints.NotBlank;

public record WithdrawalRequest(
    String currentPassword,
    @NotBlank String confirmation
) {
}
