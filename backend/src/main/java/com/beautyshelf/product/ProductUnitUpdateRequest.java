package com.beautyshelf.product;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ProductUnitUpdateRequest(
    @NotNull LocalDate expirationDate,
    @NotNull UsageStatus usageStatus,
    @Size(max = 100) String storageLocation,
    @Utf8ByteSize(max = 65_535) String memo
) {
}
