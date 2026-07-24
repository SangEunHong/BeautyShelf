package com.beautyshelf.statistics;

import com.beautyshelf.product.UsageStatus;

public record MonthlyUsageStatusCountProjection(
    int year,
    int month,
    UsageStatus usageStatus,
    long unitCount
) {
}
