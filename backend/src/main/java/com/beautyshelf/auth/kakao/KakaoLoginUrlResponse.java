package com.beautyshelf.auth.kakao;

public record KakaoLoginUrlResponse(
    String authorizationUrl,
    String state
) {
}
