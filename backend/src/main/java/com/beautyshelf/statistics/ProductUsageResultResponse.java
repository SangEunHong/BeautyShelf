package com.beautyshelf.statistics;

public record ProductUsageResultResponse(
    Long productId,
    String brand,
    String productName,
    String shadeName,
    long totalRegisteredCount,
    long currentHeldCount,
    long finishedCount,
    long discardedCount,
    Double usageRate,
    boolean isRepurchaseProduct
) {
}
