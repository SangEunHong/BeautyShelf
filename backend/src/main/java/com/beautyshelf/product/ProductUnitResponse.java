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
    EffectiveDeadlineBasis effectiveDeadlineBasis,
    UsageDeadlinePolicy usageDeadlinePolicy,
    long dDay,
    DateStatus dateStatus,
    UsageStatus usageStatus,
    boolean isExplicitRepurchase,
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
            expirationInfo.effectiveDeadlineBasis(),
            unit.getUsageDeadlinePolicy(),
            expirationInfo.dDay(),
            expirationInfo.dateStatus(),
            unit.getUsageStatus(),
            isExplicitRepurchase(unit),
            unit.getStorageLocation(),
            unit.getMemo(),
            unit.getCreatedAt(),
            unit.getUpdatedAt()
        );
    }

    private static boolean isExplicitRepurchase(ProductUnit unit) {
        AcquisitionEvent event = unit.getAcquisitionEvent();
        return event != null
            && event.getType() == AcquisitionEventType.ADDITIONAL
            && event.isCountsAsRepurchase();
    }
}
