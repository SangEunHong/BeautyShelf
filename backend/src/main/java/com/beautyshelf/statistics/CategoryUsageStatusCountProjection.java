package com.beautyshelf.statistics;

import com.beautyshelf.product.UsageStatus;

public record CategoryUsageStatusCountProjection(
    Long categoryId,
    String categoryName,
    UsageStatus usageStatus,
    long unitCount
) {
}
