package com.beautyshelf.auth.recovery;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FindIdRequest(
    @NotBlank
    @Size(max = 100)
    String name,

    @NotBlank
    @Size(min = 2, max = 30)
    String nickname
) {
}
