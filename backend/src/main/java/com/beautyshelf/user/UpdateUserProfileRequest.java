package com.beautyshelf.user;

import jakarta.validation.constraints.NotBlank;

public record UpdateUserProfileRequest(
    @NotBlank
    String nickname
) {
}
