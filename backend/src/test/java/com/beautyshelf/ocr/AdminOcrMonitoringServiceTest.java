package com.beautyshelf.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.data.domain.PageImpl;
import org.junit.jupiter.api.Test;

class AdminOcrMonitoringServiceTest {
    private final OcrUsageLogRepository repository = mock(OcrUsageLogRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-09-22T03:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final AdminOcrMonitoringService service = new AdminOcrMonitoringService(repository, clock, 3, 40, 200, 1500);

    @Test
    void summaryExcludesPendingFromSuccessRateAndAverage() {
        when(repository.countByCreatedAtBetween(any(), any())).thenReturn(7L, 21L);
        when(repository.countBySuccessTrue()).thenReturn(3L);
        when(repository.countBySuccessFalseAndFailureCodeIsNotNull()).thenReturn(2L);
        when(repository.averageCompletedDuration()).thenReturn(840.5d);

        AdminOcrMonitoringResponse result = service.summary();

        assertThat(result.todayUsage()).isEqualTo(7L);
        assertThat(result.monthlyUsage()).isEqualTo(21L);
        assertThat(result.successRate()).isEqualTo(60d);
        assertThat(result.averageDurationMs()).isEqualTo(840.5d);
        assertThat(result.limits().globalDaily()).isEqualTo(200);
    }

    @Test
    void dailyUsageFillsDatesWithZero() {
        OcrUsageLogRepository.DailyUsageProjection projection = mock(OcrUsageLogRepository.DailyUsageProjection.class);
        when(projection.getUsageDate()).thenReturn(java.sql.Date.valueOf(LocalDate.of(2026, 9, 22)));
        when(projection.getUsageCount()).thenReturn(4L);
        when(repository.countByDay(any(), any())).thenReturn(List.of(projection));

        List<AdminOcrMonitoringResponse.DailyUsage> result = service.dailyUsage();

        assertThat(result).hasSize(7);
        assertThat(result.get(0).count()).isZero();
        assertThat(result.get(6).count()).isEqualTo(4L);
    }

    @Test
    void memberUsageMapsGroupedProjectionAndKeepsPagination() {
        OcrUsageLogRepository.MemberUsageProjection projection = mock(OcrUsageLogRepository.MemberUsageProjection.class);
        when(projection.getUserId()).thenReturn(30L);
        when(projection.getTodayUsage()).thenReturn(3L);
        when(projection.getMonthlyUsage()).thenReturn(17L);
        when(projection.getSuccessCount()).thenReturn(16L);
        when(projection.getFailureCount()).thenReturn(1L);
        when(projection.getLastUsed()).thenReturn(java.time.LocalDateTime.of(2026, 9, 22, 14, 15));
        when(repository.aggregateByUser(any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of(projection)));

        var result = service.memberUsage(0, 20);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).singleElement().satisfies(item -> {
            assertThat(item.userId()).isEqualTo(30L);
            assertThat(item.todayUsage()).isEqualTo(3L);
            assertThat(item.monthlyUsage()).isEqualTo(17L);
            assertThat(item.successCount()).isEqualTo(16L);
            assertThat(item.failureCount()).isEqualTo(1L);
        });
    }
}
