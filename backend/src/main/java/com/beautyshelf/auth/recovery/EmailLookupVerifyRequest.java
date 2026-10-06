package com.beautyshelf.auth.recovery;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailLookupVerifyRequest(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Size(min = 2, max = 30) String nickname,
    @NotBlank @Pattern(regexp = "\\d{6}") String code
) {
}
