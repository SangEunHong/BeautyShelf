package com.beautyshelf.productimage;

import jakarta.validation.constraints.NotBlank;

public record ProductImageUrlRequest(
    @NotBlank String imageUrl,
    String sourceUrl
) {
}
