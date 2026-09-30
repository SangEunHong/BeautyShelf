package com.beautyshelf.product;

import java.util.List;

public record AdminProductOverviewResponse(
    List<AdminProductResponse> products,
    long totalElements,
    long expiredCount,
    long expiringSoonCount
) {
}
