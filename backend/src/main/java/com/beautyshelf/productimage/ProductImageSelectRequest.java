package com.beautyshelf.productimage;

import jakarta.validation.constraints.NotBlank;

public record ProductImageSelectRequest(
    @NotBlank String imageUrl,
    String sourceUrl,
    String productId
) {
}
