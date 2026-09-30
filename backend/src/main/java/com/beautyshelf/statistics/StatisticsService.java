package com.beautyshelf.statistics;

import com.beautyshelf.product.AcquisitionEventRepository;
import com.beautyshelf.product.ProductStatusLogRepository;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.product.UsageStatusCountProjection;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class StatisticsService {

    private static final List<UsageStatus> CURRENT_OWNED_STATUSES = List.of(
        UsageStatus.UNOPENED,
        UsageStatus.IN_USE
    );
    private static final List<UsageStatus> RESULT_STATUSES = List.of(
        UsageStatus.FINISHED,
        UsageStatus.DISCARDED
    );
    private static final int DEFAULT_MONTHLY_RESULT_MONTHS = 6;

    private final ProductUnitRepository productUnitRepository;
    private final AcquisitionEventRepository acquisitionEventRepository;
    private final ProductStatusLogRepository productStatusLogRepository;
    private final Clock clock;

    public StatisticsService(
        ProductUnitRepository productUnitRepository,
        AcquisitionEventRepository acquisitionEventRepository,
        ProductStatusLogRepository productStatusLogRepository,
        Clock clock
    ) {
        this.productUnitRepository = productUnitRepository;
        this.acquisitionEventRepository = acquisitionEventRepository;
        this.productStatusLogRepository = productStatusLogRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public StatisticsSummaryResponse getSummary(Long userId) {
        Map<UsageStatus, Long> statusCounts = getStatusCounts(userId);
        LocalDate today = LocalDate.now(clock);
        return new StatisticsSummaryResponse(
            countFor(statusCounts, UsageStatus.FINISHED),
            countFor(statusCounts, UsageStatus.DISCARDED),
            acquisitionEventRepository.findRepurchaseProductIdsByUserId(userId).size(),
            productUnitRepository.countCurrentOwnedByUserId(userId, CURRENT_OWNED_STATUSES),
            productUnitRepository.countCurrentOwnedExpiringSoon(userId, CURRENT_OWNED_STATUSES, today, today.plusDays(30)),
            productUnitRepository.countCurrentOwnedExpired(userId, CURRENT_OWNED_STATUSES, today)
        );
    }

    @Transactional(readOnly = true)
    public List<BrandStatisticsResponse> getBrandStatistics(Long userId) {
        Map<String, BrandStatisticsResponse> merged = new TreeMap<>();
        for (BrandStatisticsResponse response : productUnitRepository.findCurrentOwnedBrandStatistics(
            userId,
            CURRENT_OWNED_STATUSES
        )) {
            String brand = StringUtils.hasText(response.brand()) ? response.brand().trim() : "No brand";
            BrandStatisticsResponse current = merged.get(brand);
            merged.put(
                brand,
                current == null
                    ? new BrandStatisticsResponse(brand, response.productCount(), response.unitCount())
                    : new BrandStatisticsResponse(
                        brand,
                        current.productCount() + response.productCount(),
                        current.unitCount() + response.unitCount()
                    )
            );
        }

        return merged.values().stream()
            .sorted(Comparator.comparing(BrandStatisticsResponse::unitCount).reversed()
                .thenComparing(BrandStatisticsResponse::brand))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryStatisticsResponse> getCategoryStatistics(Long userId) {
        return productUnitRepository.findCurrentOwnedCategoryStatistics(userId, CURRENT_OWNED_STATUSES);
    }

    @Transactional(readOnly = true)
    public StatusStatisticsResponse getFinishedStatistics(Long userId) {
        return new StatusStatisticsResponse(
            UsageStatus.FINISHED,
            countFor(getStatusCounts(userId), UsageStatus.FINISHED)
        );
    }

    @Transactional(readOnly = true)
    public StatusStatisticsResponse getDiscardedStatistics(Long userId) {
        return new StatusStatisticsResponse(
            UsageStatus.DISCARDED,
            countFor(getStatusCounts(userId), UsageStatus.DISCARDED)
        );
    }

    @Transactional(readOnly = true)
    public List<ProductUsageResultResponse> getProductUsageResults(Long userId) {
        Set<Long> repurchaseProductIds = Set.copyOf(acquisitionEventRepository.findRepurchaseProductIdsByUserId(userId));
        return productUnitRepository.findProductUsageStatistics(
                userId,
                CURRENT_OWNED_STATUSES,
                UsageStatus.FINISHED,
                UsageStatus.DISCARDED
            )
            .stream()
            .map(projection -> {
                long resultCount = projection.finishedCount() + projection.discardedCount();
                Double usageRate = resultCount == 0 ? null : (projection.finishedCount() * 100.0) / resultCount;
                return new ProductUsageResultResponse(
                    projection.productId(), projection.brand(), projection.productName(), projection.shadeName(),
                    projection.totalRegisteredCount(), projection.currentHeldCount(), projection.finishedCount(),
                    projection.discardedCount(), usageRate, repurchaseProductIds.contains(projection.productId())
                );
            })
            .sorted(Comparator.comparing(ProductUsageResultResponse::finishedCount).reversed()
                .thenComparing(ProductUsageResultResponse::usageRate, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(ProductUsageResultResponse::discardedCount)
                .thenComparing(ProductUsageResultResponse::productName))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<MonthlyUsageResultResponse> getMonthlyUsageResults(Long userId) {
        YearMonth currentMonth = YearMonth.now(clock);
        YearMonth firstMonth = currentMonth.minusMonths(DEFAULT_MONTHLY_RESULT_MONTHS - 1L);
        LocalDateTime from = firstMonth.atDay(1).atStartOfDay();

        Map<YearMonth, EnumMap<UsageStatus, Long>> countsByMonth = new TreeMap<>();
        for (MonthlyUsageStatusCountProjection projection : productStatusLogRepository.findMonthlyUsageResultCounts(
            userId,
            RESULT_STATUSES,
            from
        )) {
            YearMonth month = YearMonth.of(projection.year(), projection.month());
            countsByMonth.computeIfAbsent(month, ignored -> new EnumMap<>(UsageStatus.class))
                .put(projection.usageStatus(), projection.unitCount());
        }

        List<MonthlyUsageResultResponse> results = new ArrayList<>();
        for (int index = 0; index < DEFAULT_MONTHLY_RESULT_MONTHS; index += 1) {
            YearMonth month = firstMonth.plusMonths(index);
            Map<UsageStatus, Long> monthCounts = countsByMonth.getOrDefault(month, new EnumMap<>(UsageStatus.class));
            results.add(new MonthlyUsageResultResponse(
                month.toString(),
                countFor(monthCounts, UsageStatus.FINISHED),
                countFor(monthCounts, UsageStatus.DISCARDED)
            ));
        }
        return results;
    }

    @Transactional(readOnly = true)
    public List<CategoryUsageResultResponse> getCategoryUsageResults(Long userId) {
        Map<Long, CategoryUsageAccumulator> results = new TreeMap<>();
        for (CategoryUsageStatusCountProjection projection : productUnitRepository.findUsageResultCountsByCategory(
            userId,
            RESULT_STATUSES
        )) {
            CategoryUsageAccumulator accumulator = results.computeIfAbsent(
                projection.categoryId(),
                ignored -> new CategoryUsageAccumulator(projection.categoryId(), projection.categoryName())
            );
            accumulator.add(projection.usageStatus(), projection.unitCount());
        }

        return results.values().stream()
            .map(CategoryUsageAccumulator::toResponse)
            .filter(response -> response.resultCount() > 0)
            .sorted(Comparator.comparing(CategoryUsageResultResponse::resultCount).reversed()
                .thenComparing(CategoryUsageResultResponse::categoryName))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<StatusChangedProductUnitResponse> getFinishedProducts(Long userId) {
        return getStatusChangedProducts(userId, UsageStatus.FINISHED);
    }

    @Transactional(readOnly = true)
    public List<StatusChangedProductUnitResponse> getDiscardedProducts(Long userId) {
        return getStatusChangedProducts(userId, UsageStatus.DISCARDED);
    }

    private Map<UsageStatus, Long> getStatusCounts(Long userId) {
        Map<UsageStatus, Long> counts = new EnumMap<>(UsageStatus.class);
        for (UsageStatusCountProjection projection : productUnitRepository.countByUsageStatusForUser(userId)) {
            counts.put(projection.getStatus(), projection.getCount());
        }
        return counts;
    }

    private long countFor(Map<UsageStatus, Long> counts, UsageStatus usageStatus) {
        return counts.getOrDefault(usageStatus, 0L);
    }

    private List<StatusChangedProductUnitResponse> getStatusChangedProducts(Long userId, UsageStatus usageStatus) {
        return productUnitRepository.findByUserIdAndUsageStatusOrderByUpdatedAtDesc(userId, usageStatus)
            .stream()
            .map(unit -> StatusChangedProductUnitResponse.from(
                unit,
                findLatestStatusChangedDate(unit, usageStatus),
                null
            ))
            .sorted(Comparator.comparing(
                StatusChangedProductUnitResponse::statusChangedDate,
                Comparator.nullsLast(Comparator.reverseOrder())
            ))
            .toList();
    }

    private LocalDateTime findLatestStatusChangedDate(ProductUnit unit, UsageStatus usageStatus) {
        return productStatusLogRepository.findChangedDatesByProductUnitIdAndToStatus(
                unit.getId(),
                usageStatus,
                PageRequest.of(0, 1)
            )
            .stream()
            .findFirst()
            .orElse(null);
    }

    private static final class CategoryUsageAccumulator {

        private final Long categoryId;
        private final String categoryName;
        private long finishedCount;
        private long discardedCount;

        private CategoryUsageAccumulator(Long categoryId, String categoryName) {
            this.categoryId = categoryId;
            this.categoryName = categoryName;
        }

        private void add(UsageStatus usageStatus, long count) {
            if (usageStatus == UsageStatus.FINISHED) {
                finishedCount += count;
            } else if (usageStatus == UsageStatus.DISCARDED) {
                discardedCount += count;
            }
        }

        private CategoryUsageResultResponse toResponse() {
            long resultCount = finishedCount + discardedCount;
            Double usageRate = resultCount == 0 ? null : (finishedCount * 100.0) / resultCount;
            return new CategoryUsageResultResponse(
                categoryId,
                categoryName,
                finishedCount,
                discardedCount,
                resultCount,
                usageRate
            );
        }
    }
}
