package com.beautyshelf.productimage;

public enum ProductImageUrlVerificationResult {
    VALID,
    INVALID_PROTOCOL,
    BLOCKED_ADDRESS,
    NOT_IMAGE,
    UNREACHABLE,
    TOO_LARGE,
    TOO_MANY_REDIRECTS;

    public boolean isValid() {
        return this == VALID;
    }
}
