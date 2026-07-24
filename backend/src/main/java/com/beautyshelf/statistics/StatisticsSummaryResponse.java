package com.beautyshelf.statistics;

public record StatisticsSummaryResponse(
    long finishedUnitCount,
    long discardedUnitCount,
    long repurchasedProductCount
) {
}
