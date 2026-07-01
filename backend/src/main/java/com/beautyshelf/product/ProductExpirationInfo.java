package com.beautyshelf.product;

import java.time.LocalDate;

public record ProductExpirationInfo(
    LocalDate openedExpirationDate,
    LocalDate recommendedUseByDate,
    long dDay,
    DateStatus dateStatus
) {
}
