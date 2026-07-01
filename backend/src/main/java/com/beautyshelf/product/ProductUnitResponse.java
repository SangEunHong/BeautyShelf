package com.beautyshelf.product;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ProductUnitResponse(
    Long id,
    Long productId,
    LocalDate expirationDate,
    LocalDate registeredDate,
    LocalDate openedDate,
    LocalDate openedExpirationDate,
    LocalDate recommendedUseByDate,
    long dDay,
    DateStatus dateStatus,
    UsageStatus usageStatus,
    String storageLocation,
    String memo,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {

    public static ProductUnitResponse from(ProductUnit unit) {
        ProductExpirationInfo expirationInfo = ProductExpirationCalculator.calculate(unit);

        return new ProductUnitResponse(
            unit.getId(),
            unit.getProduct().getId(),
            unit.getExpirationDate(),
            unit.getRegisteredDate(),
            unit.getOpenedDate(),
            expirationInfo.openedExpirationDate(),
            expirationInfo.recommendedUseByDate(),
            expirationInfo.dDay(),
            expirationInfo.dateStatus(),
            unit.getUsageStatus(),
            unit.getStorageLocation(),
            unit.getMemo(),
            unit.getCreatedAt(),
            unit.getUpdatedAt()
        );
    }
}
