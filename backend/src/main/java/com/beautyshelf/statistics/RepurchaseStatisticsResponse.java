package com.beautyshelf.statistics;

import java.util.List;

public record RepurchaseStatisticsResponse(
    long repurchaseProductCount,
    List<RepurchaseProductResponse> products
) {
}
