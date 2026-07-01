package com.beautyshelf.auth;

import com.beautyshelf.user.UserResponse;

public record LoginResponse(
    String accessToken,
    String tokenType,
    UserResponse user
) {
}
