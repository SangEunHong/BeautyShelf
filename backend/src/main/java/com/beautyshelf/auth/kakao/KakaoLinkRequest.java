package com.beautyshelf.auth.kakao;

import jakarta.validation.constraints.NotBlank;

public record KakaoLinkRequest(
    @NotBlank String code
) {
}
