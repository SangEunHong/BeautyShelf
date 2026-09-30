package com.beautyshelf.product;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ProductUnitBulkCreateRequest(
    @NotNull LocalDate expirationDate,
    @NotNull @Min(1) @Max(50) Integer quantity,
    UsageStatus usageStatus,
    LocalDate openedDate,
    @Size(max = 100) String storageLocation,
    @Utf8ByteSize(max = 65_535) String memo,
    Boolean countsAsRepurchase
) {
}
