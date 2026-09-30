package com.beautyshelf.ocr;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminOcrMonitoringService {
    private final OcrUsageLogRepository repository;
    private final Clock clock;
    private final int userMinuteLimit;
    private final int userDailyLimit;
    private final int globalDailyLimit;
    private final int globalMonthlyLimit;

    public AdminOcrMonitoringService(
        OcrUsageLogRepository repository,
        Clock clock,
        @Value("${app.ocr.user-minute-limit:3}") int userMinuteLimit,
        @Value("${app.ocr.user-daily-limit:40}") int userDailyLimit,
        @Value("${app.ocr.global-daily-limit:200}") int globalDailyLimit,
        @Value("${app.ocr.global-monthly-limit:1500}") int globalMonthlyLimit
    ) {
        this.repository = repository;
        this.clock = clock;
        this.userMinuteLimit = userMinuteLimit;
        this.userDailyLimit = userDailyLimit;
        this.globalDailyLimit = globalDailyLimit;
        this.globalMonthlyLimit = globalMonthlyLimit;
    }

    @Transactional(readOnly = true)
    public AdminOcrMonitoringResponse summary() {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        long totalToday = repository.countByCreatedAtBetween(dayStart, now);
        long completedSuccesses = repository.countBySuccessTrue();
        long completedFailures = repository.countBySuccessFalseAndFailureCodeIsNotNull();
        long completed = completedSuccesses + completedFailures;
        double successRate = completed == 0 ? 0d : (completedSuccesses * 100d) / completed;
        return new AdminOcrMonitoringResponse(
            totalToday,
            globalDailyLimit,
            repository.countByCreatedAtBetween(monthStart, now),
            globalMonthlyLimit,
            successRate,
            repository.averageCompletedDuration(),
            new AdminOcrMonitoringResponse.Limits(userMinuteLimit, userDailyLimit, globalDailyLimit, globalMonthlyLimit)
        );
    }

    @Transactional(readOnly = true)
    public List<AdminOcrMonitoringResponse.DailyUsage> dailyUsage() {
        LocalDate today = LocalDate.now(clock);
        LocalDate firstDay = today.minusDays(6);
        LocalDateTime start = firstDay.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        var counts = repository.countByDay(start, end);
        var byDate = new java.util.HashMap<LocalDate, Long>();
        counts.forEach(item -> byDate.put(item.getUsageDate().toLocalDate(), item.getUsageCount()));
        List<AdminOcrMonitoringResponse.DailyUsage> result = new ArrayList<>();
        for (LocalDate date = firstDay; !date.isAfter(today); date = date.plusDays(1)) {
            result.add(new AdminOcrMonitoringResponse.DailyUsage(date, byDate.getOrDefault(date, 0L)));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<OcrUsageLog> logs(int page, int size) {
        return logs(null, page, size);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<OcrUsageLog> logs(Long userId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return userId == null ? repository.findAll(pageable) : repository.findByUserId(userId, pageable);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<AdminOcrMonitoringResponse.MemberUsage> memberUsage(int page, int size) {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);
        var source = repository.aggregateByUser(today.atStartOfDay(), today.withDayOfMonth(1).atStartOfDay(), now,
            PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100)));
        return source.map(AdminOcrMonitoringResponse.MemberUsage::from);
    }
}
