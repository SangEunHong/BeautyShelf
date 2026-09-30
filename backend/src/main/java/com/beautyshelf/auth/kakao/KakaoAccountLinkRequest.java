package com.beautyshelf.auth.kakao;

import jakarta.validation.constraints.NotBlank;

public record KakaoAccountLinkRequest(@NotBlank String linkAttemptToken) {
}
