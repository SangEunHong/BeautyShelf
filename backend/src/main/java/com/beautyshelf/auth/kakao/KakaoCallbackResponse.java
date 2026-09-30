package com.beautyshelf.auth.kakao;

import com.beautyshelf.auth.LoginResponse;

public record KakaoCallbackResponse(
    String status,
    LoginResponse login,
    String linkAttemptToken,
    String maskedEmail
) {
    public static KakaoCallbackResponse authenticated(LoginResponse login) {
        return new KakaoCallbackResponse("AUTHENTICATED", login, null, null);
    }

    public static KakaoCallbackResponse linkRequired(String token, String maskedEmail) {
        return new KakaoCallbackResponse("ACCOUNT_LINK_REQUIRED", null, token, maskedEmail);
    }
}
