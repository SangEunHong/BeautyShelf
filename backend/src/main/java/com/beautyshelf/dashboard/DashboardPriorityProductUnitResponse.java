package com.beautyshelf.dashboard;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductExpirationCalculator;
import com.beautyshelf.product.ProductExpirationInfo;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.EffectiveDeadlineBasis;
import com.beautyshelf.product.UsageStatus;
import java.time.LocalDate;

public record DashboardPriorityProductUnitResponse(
    Long productId,
    Long productUnitId,
    Integer unitNo,
    String brandName,
    String productName,
    String shadeName,
    String thumbnailImageUrl,
    String representativeImageUrl,
    LocalDate recommendedUseByDate,
    LocalDate expirationDate,
    LocalDate openedExpirationDate,
    EffectiveDeadlineBasis effectiveDeadlineBasis,
    long dDay,
    UsageStatus usageStatus
) {

    public static DashboardPriorityProductUnitResponse from(ProductUnit unit, int unitNo) {
        Product product = unit.getProduct();
        ProductExpirationInfo expirationInfo = ProductExpirationCalculator.calculate(unit);
        String imageUrl = product.getImageUrl();

        return new DashboardPriorityProductUnitResponse(
            product.getId(),
            unit.getId(),
            unitNo > 0 ? unitNo : null,
            product.getBrand(),
            product.getProductName(),
            product.getShadeName(),
            imageUrl,
            imageUrl,
            expirationInfo.recommendedUseByDate(),
            unit.getExpirationDate(),
            expirationInfo.openedExpirationDate(),
            expirationInfo.effectiveDeadlineBasis(),
            expirationInfo.dDay(),
            unit.getUsageStatus()
        );
    }
}
