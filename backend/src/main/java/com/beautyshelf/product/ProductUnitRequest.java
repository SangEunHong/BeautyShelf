package com.beautyshelf.product;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record ProductUnitRequest(
    @NotNull LocalDate expirationDate,
    String storageLocation,
    String memo
) {
}
