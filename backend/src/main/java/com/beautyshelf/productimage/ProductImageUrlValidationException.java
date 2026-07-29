package com.beautyshelf.productimage;

public class ProductImageUrlValidationException extends RuntimeException {

    private final String code;

    private ProductImageUrlValidationException(String code, String message) {
        super(message);
        this.code = code;
    }

    public static ProductImageUrlValidationException from(ProductImageUrlVerificationResult result) {
        return switch (result) {
            case INVALID_PROTOCOL -> new ProductImageUrlValidationException(
                "PRODUCT_IMAGE_URL_INVALID_PROTOCOL",
                "http 또는 https로 시작하는 이미지 주소를 입력해 주세요."
            );
            case NOT_IMAGE -> new ProductImageUrlValidationException(
                "PRODUCT_IMAGE_URL_NOT_IMAGE",
                "이미지 파일 주소가 아닙니다. 상품 상세 페이지가 아닌 이미지 자체 주소를 입력해 주세요."
            );
            case BLOCKED_ADDRESS -> new ProductImageUrlValidationException(
                "PRODUCT_IMAGE_URL_NOT_PUBLIC",
                "외부에서 공개적으로 접근 가능한 이미지 주소를 입력해 주세요."
            );
            case TOO_LARGE -> new ProductImageUrlValidationException(
                "PRODUCT_IMAGE_URL_TOO_LARGE",
                "이미지 크기가 너무 큽니다. 10MB 이하의 이미지 주소를 입력해 주세요."
            );
            case TOO_MANY_REDIRECTS, UNREACHABLE -> new ProductImageUrlValidationException(
                "PRODUCT_IMAGE_URL_UNREACHABLE",
                "이미지를 불러올 수 없습니다. 외부에서 공개적으로 접근 가능한 이미지 주소인지 확인해 주세요."
            );
            case VALID -> throw new IllegalArgumentException("A valid image URL cannot create a validation exception.");
        };
    }

    public String getCode() {
        return code;
    }
}
