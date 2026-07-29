package com.beautyshelf.productimage;

public interface ProductImageUrlVerifier {

    boolean isAccessibleImage(String imageUrl);

    default ProductImageUrlVerificationResult verify(String imageUrl) {
        return isAccessibleImage(imageUrl)
            ? ProductImageUrlVerificationResult.VALID
            : ProductImageUrlVerificationResult.UNREACHABLE;
    }
}
