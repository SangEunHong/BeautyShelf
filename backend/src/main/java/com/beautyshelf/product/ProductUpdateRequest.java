package com.beautyshelf.product;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ProductUpdateRequest(
    @NotNull ProductType productType,
    String brand,
    @NotBlank String productName,
    String shadeName,
    @NotNull Long categoryId,
    Integer periodAfterOpeningMonths,
    BigDecimal defaultPrice,
    String defaultStorageLocation,
    String memo
) {
}
