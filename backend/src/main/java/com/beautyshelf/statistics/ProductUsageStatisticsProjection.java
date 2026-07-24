package com.beautyshelf.statistics;

public record ProductUsageStatisticsProjection(
    Long productId,
    String brand,
    String productName,
    String shadeName,
    long totalRegisteredCount,
    long currentHeldCount,
    long finishedCount,
    long discardedCount
) {
}
