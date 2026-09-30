package com.beautyshelf.product;

import java.time.LocalDate;

public record AdminProductResponse(
    Long id,
    String productName,
    String brand,
    String imageUrl,
    Long categoryId,
    String categoryName,
    Long userId,
    String userNickname,
    String userEmail,
    long totalUnitCount,
    UsageStatus usageStatus,
    Long dDay,
    DateStatus dateStatus,
    LocalDate registeredDate
) {
}
