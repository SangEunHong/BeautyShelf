package com.beautyshelf.product;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import com.beautyshelf.statistics.MonthlyUsageStatusCountProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductStatusLogRepository extends JpaRepository<ProductStatusLog, Long> {

    void deleteByUserId(Long userId);

    @Query("""
        select log.changedAt
        from ProductStatusLog log
        where log.productUnit.id = :productUnitId
        and log.toStatus = :toStatus
        order by log.changedAt desc
        """)
    List<LocalDateTime> findChangedDatesByProductUnitIdAndToStatus(
        @Param("productUnitId") Long productUnitId,
        @Param("toStatus") UsageStatus toStatus,
        Pageable pageable
    );

    @Query("""
        select new com.beautyshelf.statistics.MonthlyUsageStatusCountProjection(
            year(log.changedAt),
            month(log.changedAt),
            log.toStatus,
            count(log)
        )
        from ProductStatusLog log
        where log.user.id = :userId
        and log.toStatus in :usageStatuses
        and log.changedAt >= :from
        group by year(log.changedAt), month(log.changedAt), log.toStatus
        order by year(log.changedAt), month(log.changedAt)
        """)
    List<MonthlyUsageStatusCountProjection> findMonthlyUsageResultCounts(
        @Param("userId") Long userId,
        @Param("usageStatuses") Collection<UsageStatus> usageStatuses,
        @Param("from") LocalDateTime from
    );
}
