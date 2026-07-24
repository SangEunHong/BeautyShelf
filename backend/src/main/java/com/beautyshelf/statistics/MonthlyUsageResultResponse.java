package com.beautyshelf.statistics;

public record MonthlyUsageResultResponse(
    String month,
    long finishedCount,
    long discardedCount
) {
}
