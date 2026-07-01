package com.beautyshelf.statistics;

public record CategoryStatisticsResponse(
    Long categoryId,
    String categoryName,
    long productCount,
    long unitCount
) {
}
