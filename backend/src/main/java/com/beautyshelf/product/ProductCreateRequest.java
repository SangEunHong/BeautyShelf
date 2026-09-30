package com.beautyshelf.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record ProductCreateRequest(
    @NotNull ProductType productType,
    @Size(max = 100) String brand,
    @NotBlank @Size(max = 255) String productName,
    @Size(max = 100) String shadeName,
    @NotNull Long categoryId,
    @NotNull @Min(1) Integer quantity,
    @Min(0) Integer periodAfterOpeningMonths,
    @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal defaultPrice,
    @Size(max = 100) String defaultStorageLocation,
    @Utf8ByteSize(max = 65_535) String memo,
    @Valid List<ProductUnitRequest> units
) {
}
