package com.beautyshelf.statistics;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.UsageStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record StatusChangedProductUnitResponse(
    Long productUnitId,
    Long productId,
    String brand,
    String productName,
    String shadeName,
    String imageUrl,
    LocalDate registeredDate,
    LocalDate openedDate,
    LocalDateTime statusChangedDate,
    LocalDate expirationDate,
    UsageStatus usageStatus,
    String discardReason
) {

    public static StatusChangedProductUnitResponse from(
        ProductUnit unit,
        LocalDateTime statusChangedDate,
        String discardReason
    ) {
        Product product = unit.getProduct();

        return new StatusChangedProductUnitResponse(
            unit.getId(),
            product.getId(),
            product.getBrand(),
            product.getProductName(),
            product.getShadeName(),
            product.getImageUrl(),
            unit.getRegisteredDate(),
            unit.getOpenedDate(),
            statusChangedDate,
            unit.getExpirationDate(),
            unit.getUsageStatus(),
            discardReason
        );
    }
}
