package com.beautyshelf.statistics;

public record CategoryUsageResultResponse(
    Long categoryId,
    String categoryName,
    long finishedCount,
    long discardedCount,
    long resultCount,
    Double usageRate
) {
}
