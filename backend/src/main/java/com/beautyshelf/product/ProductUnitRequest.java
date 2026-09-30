package com.beautyshelf.product;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ProductUnitRequest(
    @NotNull LocalDate expirationDate,
    UsageStatus usageStatus,
    LocalDate openedDate,
    @Size(max = 100) String storageLocation,
    @Utf8ByteSize(max = 65_535) String memo
) {
}
