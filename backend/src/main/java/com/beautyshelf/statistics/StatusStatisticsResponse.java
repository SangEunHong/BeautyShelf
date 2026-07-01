package com.beautyshelf.statistics;

import com.beautyshelf.product.UsageStatus;

public record StatusStatisticsResponse(
    UsageStatus usageStatus,
    long unitCount
) {
}
