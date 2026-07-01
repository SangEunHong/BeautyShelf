package com.beautyshelf.dashboard;

import com.beautyshelf.notification.NotificationResponse;
import com.beautyshelf.product.ProductListResponse;
import com.beautyshelf.product.ProductUnitResponse;
import java.util.List;

public record DashboardResponse(
    long totalProductCount,
    long inUseUnitCount,
    long unopenedUnitCount,
    long sampleProductCount,
    long expiringUnitCount,
    long expiredUnitCount,
    List<ProductListResponse> recentProducts,
    List<ProductUnitResponse> firstUseToday,
    List<NotificationResponse> recentNotifications
) {
}
