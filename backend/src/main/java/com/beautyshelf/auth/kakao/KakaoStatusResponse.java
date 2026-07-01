package com.beautyshelf.auth.kakao;

public record KakaoStatusResponse(
    boolean linked,
    String providerUserId,
    String email
) {
}
