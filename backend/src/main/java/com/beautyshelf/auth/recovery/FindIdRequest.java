package com.beautyshelf.auth.recovery;

import jakarta.validation.constraints.NotBlank;

public record FindIdRequest(
    @NotBlank
    String nickname
) {
}
