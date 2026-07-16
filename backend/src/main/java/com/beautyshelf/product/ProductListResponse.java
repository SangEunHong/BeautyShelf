package com.beautyshelf.product;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Collectors;

public record ProductListResponse(
    Long id,
    ProductType productType,
    String brand,
    String productName,
    String shadeName,
    Long categoryId,
    String categoryName,
    Integer periodAfterOpeningMonths,
    BigDecimal defaultPrice,
    String defaultStorageLocation,
    String memo,
    String imageUrl,
    ProductImageSourceType imageSourceType,
    String imageSourceUrl,
    String imageProductId,
    long totalUnitCount,
    long unopenedUnitCount,
    LocalDate nearestRecommendedUseByDate,
    Long nearestDDay,
    DateStatus nearestDateStatus,
    UsageStatus nearestUsageStatus,
    LocalDate nearestExpirationDate,
    LocalDate nearestOpenedExpirationDate,
    boolean multipleOwned,
    boolean repurchase,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {

    public static ProductListResponse from(Product product) {
        long totalUnitCount = product.getUnits().size();
        long unopenedUnitCount = product.getUnits()
            .stream()
            .filter(unit -> unit.getUsageStatus() == UsageStatus.UNOPENED)
            .count();
        Optional<ProductUnit> nearestUnit = product.getUnits()
            .stream()
            .filter(unit -> unit.getUsageStatus() == UsageStatus.UNOPENED
                || unit.getUsageStatus() == UsageStatus.IN_USE)
            .min(Comparator.comparing(unit -> ProductExpirationCalculator.calculate(unit).recommendedUseByDate()));
        Optional<ProductExpirationInfo> nearestExpiration = nearestUnit.map(ProductExpirationCalculator::calculate);
        boolean multipleOwned = totalUnitCount >= 2;
        boolean repurchase = product.getUnits()
            .stream()
            .map(ProductUnit::getRegisteredDate)
            .collect(Collectors.toSet())
            .size() >= 2;

        return new ProductListResponse(
            product.getId(),
            product.getProductType(),
            product.getBrand(),
            product.getProductName(),
            product.getShadeName(),
            product.getCategory().getId(),
            product.getCategory().getName(),
            product.getPeriodAfterOpeningMonths(),
            product.getDefaultPrice(),
            product.getDefaultStorageLocation(),
            product.getMemo(),
            product.getImageUrl(),
            product.getImageSourceType(),
            product.getImageSourceUrl(),
            product.getImageProductId(),
            totalUnitCount,
            unopenedUnitCount,
            nearestExpiration.map(ProductExpirationInfo::recommendedUseByDate).orElse(null),
            nearestExpiration.map(ProductExpirationInfo::dDay).orElse(null),
            nearestExpiration.map(ProductExpirationInfo::dateStatus).orElse(null),
            nearestUnit.map(ProductUnit::getUsageStatus).orElse(null),
            nearestUnit.map(ProductUnit::getExpirationDate).orElse(null),
            nearestExpiration.map(ProductExpirationInfo::openedExpirationDate).orElse(null),
            multipleOwned,
            repurchase,
            product.getCreatedAt(),
            product.getUpdatedAt()
        );
    }
}
