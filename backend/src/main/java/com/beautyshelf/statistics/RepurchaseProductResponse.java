package com.beautyshelf.statistics;

public record RepurchaseProductResponse(
    Long productId,
    String brand,
    String productName,
    long unitCount,
    long registeredDateCount
) {
}
