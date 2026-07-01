package com.beautyshelf.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public record ProductCreateRequest(
    @NotNull ProductType productType,
    String brand,
    @NotBlank String productName,
    String shadeName,
    @NotNull Long categoryId,
    @NotNull @Min(1) Integer quantity,
    Integer periodAfterOpeningMonths,
    BigDecimal defaultPrice,
    String defaultStorageLocation,
    String memo,
    @Valid List<ProductUnitRequest> units
) {
}
