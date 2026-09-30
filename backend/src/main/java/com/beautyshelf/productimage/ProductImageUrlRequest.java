package com.beautyshelf.productimage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductImageUrlRequest(
    @NotBlank @Size(max = 1000) String imageUrl,
    @Size(max = 1000) @HttpSourceUrl String sourceUrl
) {
}
