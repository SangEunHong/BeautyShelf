package com.beautyshelf.product;

public record ProductDuplicateCandidateResponse(
    Long id,
    String brand,
    String productName,
    String shadeName,
    String imageUrl,
    long currentHeldCount
) {
    public static ProductDuplicateCandidateResponse from(Product product) {
        long currentHeldCount = product.getUnits().stream()
            .filter(unit -> unit.getUsageStatus() == UsageStatus.UNOPENED || unit.getUsageStatus() == UsageStatus.IN_USE)
            .count();
        return new ProductDuplicateCandidateResponse(
            product.getId(),
            product.getBrand(),
            product.getProductName(),
            product.getShadeName(),
            product.getImageUrl(),
            currentHeldCount
        );
    }
}
