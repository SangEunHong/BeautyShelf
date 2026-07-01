package com.beautyshelf.auth.kakao;

public interface KakaoOAuthClient {

    KakaoTokenResponse requestToken(String code, String redirectUri);

    KakaoUserInfo requestUserInfo(String accessToken);
}
