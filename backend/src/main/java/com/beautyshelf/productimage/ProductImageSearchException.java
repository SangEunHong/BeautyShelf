package com.beautyshelf.productimage;

import org.springframework.http.HttpStatus;

public class ProductImageSearchException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private ProductImageSearchException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public static ProductImageSearchException configurationMissing() {
        return new ProductImageSearchException(
            HttpStatus.SERVICE_UNAVAILABLE,
            "IMAGE_SEARCH_CONFIGURATION_MISSING",
            "이미지 검색 설정이 필요합니다.",
            null
        );
    }

    public static ProductImageSearchException unavailable(Throwable cause) {
        return new ProductImageSearchException(
            HttpStatus.SERVICE_UNAVAILABLE,
            "IMAGE_SEARCH_UNAVAILABLE",
            "이미지 검색을 일시적으로 사용할 수 없습니다.",
            cause
        );
    }

    public static ProductImageSearchException failed(Throwable cause) {
        return new ProductImageSearchException(
            HttpStatus.BAD_GATEWAY,
            "IMAGE_SEARCH_FAILED",
            "이미지 검색을 일시적으로 사용할 수 없습니다.",
            cause
        );
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}