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
        EffectiveDeadlineBasis basis = resolveBasis(unit, openedExpirationDate);
        LocalDate recommendedUseByDate = basis == EffectiveDeadlineBasis.OPENED_EXPIRATION_DATE
            ? openedExpirationDate
            : unit.getExpirationDate();
        if (recommendedUseByDate == null) {
            throw new IllegalStateException("A product unit needs an expiration date or an opened expiration date.");
        }
        long dDay = ChronoUnit.DAYS.between(today, recommendedUseByDate);

        return new ProductExpirationInfo(
            openedExpirationDate,
            recommendedUseByDate,
            basis,
            dDay,
            toDateStatus(dDay)
        );
    }

    private static LocalDate calculateOpenedExpirationDate(ProductUnit unit) {
        Integer periodAfterOpeningMonths = unit.getProduct().getPeriodAfterOpeningMonths();
        if (unit.getOpenedDate() == null || periodAfterOpeningMonths == null) {
            return null;
        }

        LocalDate openedExpirationDate = unit.getOpenedDate().plusMonths(periodAfterOpeningMonths);
        LocalDate expirationDate = unit.getExpirationDate();
        return expirationDate != null && openedExpirationDate.isAfter(expirationDate)
            ? expirationDate
            : openedExpirationDate;
    }

    private static EffectiveDeadlineBasis resolveBasis(ProductUnit unit, LocalDate openedExpirationDate) {
        if (unit.getUsageDeadlinePolicy() == UsageDeadlinePolicy.EXPIRATION_DATE
            && unit.getExpirationDate() != null) {
            return EffectiveDeadlineBasis.EXPIRATION_DATE;
        }
        if (openedExpirationDate != null
            && (unit.getExpirationDate() == null || openedExpirationDate.isBefore(unit.getExpirationDate()))) {
            return EffectiveDeadlineBasis.OPENED_EXPIRATION_DATE;
        }
        return EffectiveDeadlineBasis.EXPIRATION_DATE;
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
