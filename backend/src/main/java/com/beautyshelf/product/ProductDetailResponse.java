package com.beautyshelf.product;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public record ProductDetailResponse(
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
    Long featuredProductUnitId,
    long totalUnitCount,
    long unopenedUnitCount,
    LocalDate nearestRecommendedUseByDate,
    Long nearestDDay,
    DateStatus nearestDateStatus,
    UsageStatus nearestUsageStatus,
    LocalDate nearestExpirationDate,
    LocalDate nearestOpenedExpirationDate,
    EffectiveDeadlineBasis nearestEffectiveDeadlineBasis,
    boolean multipleOwned,
    long totalRegisteredCount,
    long currentHeldCount,
    long finishedCount,
    long discardedCount,
    Double usageRate,
    boolean isRepurchaseProduct,
    List<ProductUnitResponse> units,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {

    public static ProductDetailResponse from(Product product, boolean isRepurchaseProduct) {
        List<ProductUnitResponse> units = product.getUnits()
            .stream()
            .map(ProductUnitResponse::from)
            .toList();
        long unopenedUnitCount = product.getUnits()
            .stream()
            .filter(unit -> unit.getUsageStatus() == UsageStatus.UNOPENED)
            .count();
        Optional<ProductUnit> nearestUnit = findDisplayUnit(product);
        Optional<ProductExpirationInfo> nearestExpiration = nearestUnit.map(ProductExpirationCalculator::calculate);
        long currentHeldCount = product.getUnits().stream()
            .filter(unit -> unit.getUsageStatus() == UsageStatus.UNOPENED || unit.getUsageStatus() == UsageStatus.IN_USE)
            .count();
        long finishedCount = product.getUnits().stream().filter(unit -> unit.getUsageStatus() == UsageStatus.FINISHED).count();
        long discardedCount = product.getUnits().stream().filter(unit -> unit.getUsageStatus() == UsageStatus.DISCARDED).count();
        long resultCount = finishedCount + discardedCount;
        Double usageRate = resultCount == 0 ? null : (finishedCount * 100.0) / resultCount;
        boolean multipleOwned = currentHeldCount >= 2;

        return new ProductDetailResponse(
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
            product.getFeaturedProductUnitId(),
            product.getUnits().size(),
            unopenedUnitCount,
            nearestExpiration.map(ProductExpirationInfo::recommendedUseByDate).orElse(null),
            nearestExpiration.map(ProductExpirationInfo::dDay).orElse(null),
            nearestExpiration.map(ProductExpirationInfo::dateStatus).orElse(null),
            nearestUnit.map(ProductUnit::getUsageStatus).orElse(null),
            nearestUnit.map(ProductUnit::getExpirationDate).orElse(null),
            nearestExpiration.map(ProductExpirationInfo::openedExpirationDate).orElse(null),
            nearestExpiration.map(ProductExpirationInfo::effectiveDeadlineBasis).orElse(null),
            multipleOwned,
            product.getUnits().size(),
            currentHeldCount,
            finishedCount,
            discardedCount,
            usageRate,
            isRepurchaseProduct,
            units,
            product.getCreatedAt(),
            product.getUpdatedAt()
        );
    }

    private static Optional<ProductUnit> findDisplayUnit(Product product) {
        Optional<ProductUnit> featuredUnit = product.getUnits().stream()
            .filter(unit -> product.getFeaturedProductUnitId() != null
                && product.getFeaturedProductUnitId().equals(unit.getId()))
            .filter(unit -> unit.getUsageStatus() == UsageStatus.UNOPENED || unit.getUsageStatus() == UsageStatus.IN_USE)
            .findFirst();
        if (featuredUnit.isPresent()) {
            return featuredUnit;
        }
        return product.getUnits()
            .stream()
            .filter(unit -> unit.getUsageStatus() == UsageStatus.UNOPENED || unit.getUsageStatus() == UsageStatus.IN_USE)
            .min(Comparator.comparing(unit -> ProductExpirationCalculator.calculate(unit).recommendedUseByDate()));
    }
}
