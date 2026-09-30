package com.beautyshelf.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ProductExpirationCalculatorTest {

    @Test
    void usesLocalDatePlusMonthsForOpenedExpirationAtMonthEnd() {
        ProductUnit unit = unit(
            LocalDate.of(2024, 12, 31),
            LocalDate.of(2024, 1, 31),
            1,
            UsageDeadlinePolicy.RECOMMENDED_DATE
        );

        ProductExpirationInfo result = ProductExpirationCalculator.calculate(unit, LocalDate.of(2024, 2, 1));

        assertThat(result.openedExpirationDate()).isEqualTo(LocalDate.of(2024, 2, 29));
        assertThat(result.recommendedUseByDate()).isEqualTo(LocalDate.of(2024, 2, 29));
        assertThat(result.effectiveDeadlineBasis()).isEqualTo(EffectiveDeadlineBasis.OPENED_EXPIRATION_DATE);
    }

    @Test
    void usesExpirationDateWhenItIsEarlierOrUserSelectedIt() {
        ProductUnit earlierExpiration = unit(
            LocalDate.of(2026, 6, 30),
            LocalDate.of(2026, 1, 31),
            6,
            UsageDeadlinePolicy.RECOMMENDED_DATE
        );
        ProductUnit selectedExpiration = unit(
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2026, 1, 31),
            6,
            UsageDeadlinePolicy.EXPIRATION_DATE
        );

        ProductExpirationInfo earlierExpirationInfo = ProductExpirationCalculator.calculate(earlierExpiration, LocalDate.of(2026, 6, 1));

        assertThat(earlierExpirationInfo.openedExpirationDate()).isEqualTo(LocalDate.of(2026, 6, 30));
        assertThat(earlierExpirationInfo.recommendedUseByDate()).isEqualTo(LocalDate.of(2026, 6, 30));
        assertThat(ProductExpirationCalculator.calculate(selectedExpiration, LocalDate.of(2026, 6, 1)).recommendedUseByDate())
            .isEqualTo(LocalDate.of(2026, 12, 31));
    }

    private ProductUnit unit(
        LocalDate expirationDate,
        LocalDate openedDate,
        int periodAfterOpeningMonths,
        UsageDeadlinePolicy policy
    ) {
        Product product = mock(Product.class);
        ProductUnit unit = mock(ProductUnit.class);
        when(product.getPeriodAfterOpeningMonths()).thenReturn(periodAfterOpeningMonths);
        when(unit.getProduct()).thenReturn(product);
        when(unit.getExpirationDate()).thenReturn(expirationDate);
        when(unit.getOpenedDate()).thenReturn(openedDate);
        when(unit.getUsageDeadlinePolicy()).thenReturn(policy);
        return unit;
    }
}
