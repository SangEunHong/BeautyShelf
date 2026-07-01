package com.beautyshelf.productimage;

public record ProductImageCandidateResponse(
    String title,
    String imageUrl,
    String sourceUrl,
    String productId,
    String mallName,
    int score
) {
}
