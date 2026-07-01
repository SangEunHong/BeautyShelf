package com.beautyshelf.statistics;

public record BrandStatisticsResponse(
    String brand,
    long productCount,
    long unitCount
) {
}
