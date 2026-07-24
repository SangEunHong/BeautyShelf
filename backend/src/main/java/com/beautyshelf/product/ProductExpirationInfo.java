package com.beautyshelf.product;

import java.time.LocalDate;

public record ProductExpirationInfo(
    LocalDate openedExpirationDate,
    LocalDate recommendedUseByDate,
    EffectiveDeadlineBasis effectiveDeadlineBasis,
    long dDay,
    DateStatus dateStatus
) {
}
