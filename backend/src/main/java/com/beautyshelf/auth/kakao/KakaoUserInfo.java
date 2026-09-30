package com.beautyshelf.auth.kakao;

public record KakaoUserInfo(
    String providerUserId,
    String email,
    String nickname,
    boolean emailValid,
    boolean emailVerified
) {
}
