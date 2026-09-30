package com.beautyshelf.auth.kakao;

import jakarta.validation.constraints.NotBlank;

public record KakaoAccountLinkVerifyRequest(@NotBlank String linkAttemptToken, @NotBlank String code) {
}
