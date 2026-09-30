package com.beautyshelf.productimage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductImageSelectRequest(
    @NotBlank @Size(max = 1000) String imageUrl,
    @Size(max = 1000) @HttpSourceUrl String sourceUrl,
    @Size(max = 100) String productId
) {
}
