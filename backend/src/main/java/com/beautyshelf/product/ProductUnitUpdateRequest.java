package com.beautyshelf.product;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ProductUnitUpdateRequest(
    @NotNull LocalDate expirationDate,
    @NotNull UsageStatus usageStatus,
    String storageLocation,
    String memo
) {
}
