package com.beautyshelf.product;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ProductUnitBulkCreateRequest(
    @NotNull LocalDate expirationDate,
    @NotNull @Min(1) @Max(50) Integer quantity,
    UsageStatus usageStatus,
    LocalDate openedDate,
    String storageLocation,
    String memo,
    Boolean countsAsRepurchase
) {
}
