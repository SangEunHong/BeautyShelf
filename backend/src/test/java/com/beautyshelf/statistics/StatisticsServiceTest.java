package com.beautyshelf.statistics;

import com.beautyshelf.product.AcquisitionEventRepository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.product.ProductStatusLogRepository;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.product.UsageStatusCountProjection;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StatisticsServiceTest {

    private final ProductUnitRepository productUnitRepository = mock(ProductUnitRepository.class);
    private final AcquisitionEventRepository acquisitionEventRepository = mock(AcquisitionEventRepository.class);
    private final ProductStatusLogRepository productStatusLogRepository = mock(ProductStatusLogRepository.class);
    private StatisticsService statisticsService;

    @BeforeEach
    void setUp() {
        statisticsService = new StatisticsService(
            productUnitRepository,
            acquisitionEventRepository,
            productStatusLogRepository,
            Clock.fixed(Instant.parse("2026-07-24T00:00:00Z"), ZoneId.of("Asia/Seoul"))
        );
    }

    @Test
    void summaryCountsFinishedDiscardedAndExplicitRepurchaseProducts() {
        when(productUnitRepository.countByUsageStatusForUser(1L)).thenReturn(List.of(
            statusCount(UsageStatus.UNOPENED, 2),
            statusCount(UsageStatus.FINISHED, 4),
            statusCount(UsageStatus.DISCARDED, 2)
        ));
        when(productUnitRepository.findProductUsageStatistics(any(), any(), any(), any())).thenReturn(List.of(
            new ProductUsageStatisticsProjection(10L, "Brand A", "Product A", null, 4, 0, 3, 1),
            new ProductUsageStatisticsProjection(20L, "Brand B", "Product B", null, 3, 2, 1, 0)
        ));
        when(acquisitionEventRepository.findRepurchaseProductIdsByUserId(1L)).thenReturn(List.of(10L));

        StatisticsSummaryResponse result = statisticsService.getSummary(1L);

        assertThat(result.finishedUnitCount()).isEqualTo(4);
        assertThat(result.discardedUnitCount()).isEqualTo(2);
        assertThat(result.repurchasedProductCount()).isEqualTo(1);
    }

    @Test
    void monthlyUsageResultsUseStatusLogMonthsAndIncludeEmptyMonths() {
        when(productStatusLogRepository.findMonthlyUsageResultCounts(eq(1L), any(), any())).thenReturn(List.of(
            new MonthlyUsageStatusCountProjection(2026, 5, UsageStatus.FINISHED, 2),
            new MonthlyUsageStatusCountProjection(2026, 5, UsageStatus.DISCARDED, 1),
            new MonthlyUsageStatusCountProjection(2026, 6, UsageStatus.FINISHED, 1)
        ));

        List<MonthlyUsageResultResponse> results = statisticsService.getMonthlyUsageResults(1L);

        assertThat(results).extracting(MonthlyUsageResultResponse::month)
            .containsExactly("2026-02", "2026-03", "2026-04", "2026-05", "2026-06", "2026-07");
        assertThat(results.get(3)).extracting(
            MonthlyUsageResultResponse::finishedCount,
            MonthlyUsageResultResponse::discardedCount
        ).containsExactly(2L, 1L);
        assertThat(results.get(4)).extracting(
            MonthlyUsageResultResponse::finishedCount,
            MonthlyUsageResultResponse::discardedCount
        ).containsExactly(1L, 0L);
    }

    @Test
    void categoryUsageResultsUseFinishedAndDiscardedUnitsOnly() {
        when(productUnitRepository.findUsageResultCountsByCategory(eq(1L), any())).thenReturn(List.of(
            new CategoryUsageStatusCountProjection(10L, "기초", UsageStatus.FINISHED, 3),
            new CategoryUsageStatusCountProjection(10L, "기초", UsageStatus.DISCARDED, 1),
            new CategoryUsageStatusCountProjection(20L, "향수", UsageStatus.UNOPENED, 4)
        ));

        List<CategoryUsageResultResponse> results = statisticsService.getCategoryUsageResults(1L);

        assertThat(results).hasSize(1);
        CategoryUsageResultResponse result = results.getFirst();
        assertThat(result.categoryName()).isEqualTo("기초");
        assertThat(result.finishedCount()).isEqualTo(3);
        assertThat(result.discardedCount()).isEqualTo(1);
        assertThat(result.resultCount()).isEqualTo(4);
        assertThat(result.usageRate()).isEqualTo(75.0);
    }

    @Test
    void productUsageResultsUseExplicitRepurchaseEventsInsteadOfFinishedCounts() {
        when(productUnitRepository.findProductUsageStatistics(any(), any(), any(), any())).thenReturn(List.of(
            new ProductUsageStatisticsProjection(10L, "Brand A", "Product A", null, 4, 1, 3, 1),
            new ProductUsageStatisticsProjection(20L, "Brand B", "Product B", null, 5, 4, 1, 0)
        ));
        when(acquisitionEventRepository.findRepurchaseProductIdsByUserId(1L)).thenReturn(List.of(20L));

        List<ProductUsageResultResponse> result = statisticsService.getProductUsageResults(1L);

        assertThat(result).extracting(ProductUsageResultResponse::isRepurchaseProduct).containsExactly(false, true);
        assertThat(result.getFirst().usageRate()).isEqualTo(75.0);
        verify(acquisitionEventRepository).findRepurchaseProductIdsByUserId(1L);
    }

    private UsageStatusCountProjection statusCount(UsageStatus status, long count) {
        return new UsageStatusCountProjection() {
            @Override
            public UsageStatus getStatus() {
                return status;
            }

            @Override
            public long getCount() {
                return count;
            }
        };
    }
}
