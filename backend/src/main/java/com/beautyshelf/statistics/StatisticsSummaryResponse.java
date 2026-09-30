package com.beautyshelf.statistics;

public record StatisticsSummaryResponse(
    long finishedUnitCount,
    long discardedUnitCount,
    long repurchasedProductCount,
    long currentOwnedUnitCount,
    long expiringSoonUnitCount,
    long expiredUnitCount
) {
}
