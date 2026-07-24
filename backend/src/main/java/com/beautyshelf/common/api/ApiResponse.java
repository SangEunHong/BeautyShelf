package com.beautyshelf.common.api;

import java.time.LocalDateTime;

public record ApiResponse<T>(
    boolean success,
    T data,
    ApiError error,
    LocalDateTime timestamp
) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, LocalDateTime.now());
    }

    public static ApiResponse<Void> error(ApiError error) {
        return new ApiResponse<>(false, null, error, LocalDateTime.now());
    }

    public static <T> ApiResponse<T> error(T data, ApiError error) {
        return new ApiResponse<>(false, data, error, LocalDateTime.now());
    }
}
