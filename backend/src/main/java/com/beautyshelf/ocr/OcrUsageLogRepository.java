package com.beautyshelf.ocr;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;

public interface OcrUsageLogRepository extends JpaRepository<OcrUsageLog, Long> {
    long countByUserIdAndCreatedAtGreaterThanEqual(Long userId, LocalDateTime since);
    long countByUserIdAndCreatedAtBetween(Long userId, LocalDateTime start, LocalDateTime end);
    long countByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    long countByCreatedAtBetweenAndSuccessTrue(LocalDateTime start, LocalDateTime end);

    long countByCreatedAtBetweenAndSuccessFalseAndFailureCodeIsNotNull(LocalDateTime start, LocalDateTime end);

    long countBySuccessTrue();

    long countBySuccessFalseAndFailureCodeIsNotNull();

    @Query("select coalesce(avg(o.durationMs), 0) from OcrUsageLog o where o.success = true or o.failureCode is not null")
    double averageCompletedDuration();

    @Query(value = "select date(created_at) as usageDate, count(*) as usageCount from ocr_usage_logs where created_at >= :start and created_at < :end group by date(created_at) order by usageDate", nativeQuery = true)
    List<DailyUsageProjection> countByDay(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query(value = "select l.user_id as userId, u.nickname as nickname, sum(case when l.created_at >= :todayStart and l.created_at < :nowAt then 1 else 0 end) as todayUsage, sum(case when l.created_at >= :monthStart and l.created_at < :nowAt then 1 else 0 end) as monthlyUsage, sum(case when l.success = true then 1 else 0 end) as successCount, sum(case when l.success = false and l.failure_code is not null then 1 else 0 end) as failureCount, max(l.created_at) as lastUsed from ocr_usage_logs l join users u on u.id = l.user_id group by l.user_id, u.nickname order by monthlyUsage desc, lastUsed desc",
        countQuery = "select count(distinct user_id) from ocr_usage_logs", nativeQuery = true)
    Page<MemberUsageProjection> aggregateByUser(@Param("todayStart") LocalDateTime todayStart,
        @Param("monthStart") LocalDateTime monthStart, @Param("nowAt") LocalDateTime nowAt, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "user")
    Page<OcrUsageLog> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Page<OcrUsageLog> findByUserId(Long userId, Pageable pageable);

    interface DailyUsageProjection {
        java.sql.Date getUsageDate();
        long getUsageCount();
    }

    interface MemberUsageProjection {
        Long getUserId();
        String getNickname();
        long getTodayUsage();
        long getMonthlyUsage();
        long getSuccessCount();
        long getFailureCount();
        java.time.LocalDateTime getLastUsed();
    }
}
