package com.beautyshelf.product;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class ProductExpirationCalculator {

    private static final int DEFAULT_EXPIRING_THRESHOLD_DAYS = 30;

    private ProductExpirationCalculator() {
    }

    public static ProductExpirationInfo calculate(ProductUnit unit) {
        return calculate(unit, LocalDate.now());
    }

    public static ProductExpirationInfo calculate(ProductUnit unit, LocalDate today) {
        LocalDate openedExpirationDate = calculateOpenedExpirationDate(unit);
        LocalDate recommendedUseByDate = min(unit.getExpirationDate(), openedExpirationDate);
        long dDay = ChronoUnit.DAYS.between(today, recommendedUseByDate);

        return new ProductExpirationInfo(
            openedExpirationDate,
            recommendedUseByDate,
            dDay,
            toDateStatus(dDay)
        );
    }

    private static LocalDate calculateOpenedExpirationDate(ProductUnit unit) {
        Integer periodAfterOpeningMonths = unit.getProduct().getPeriodAfterOpeningMonths();
        if (unit.getOpenedDate() == null || periodAfterOpeningMonths == null) {
            return null;
        }

        return unit.getOpenedDate().plusMonths(periodAfterOpeningMonths);
    }

    private static LocalDate min(LocalDate first, LocalDate second) {
        if (second == null || first.isBefore(second)) {
            return first;
        }
        return second;
    }

    private static DateStatus toDateStatus(long dDay) {
        if (dDay < 0) {
            return DateStatus.EXPIRED;
        }
        if (dDay <= DEFAULT_EXPIRING_THRESHOLD_DAYS) {
            return DateStatus.EXPIRING;
        }
        return DateStatus.SAFE;
    }
}
