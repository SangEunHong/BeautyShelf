package com.beautyshelf.ocr;

import com.beautyshelf.common.api.AdminPageResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;

public record AdminOcrMonitoringResponse(
    long todayUsage,
    int todayLimit,
    long monthlyUsage,
    int monthlyLimit,
    double successRate,
    double averageDurationMs,
    Limits limits
) {
    public record Limits(int userMinute, int userDaily, int globalDaily, int globalMonthly) { }

    public record DailyUsage(LocalDate date, long count) { }

    public record MemberUsage(Long userId, String nickname, long todayUsage, long monthlyUsage,
                              long successCount, long failureCount, LocalDateTime lastUsed) {
        static MemberUsage from(OcrUsageLogRepository.MemberUsageProjection projection) {
            return new MemberUsage(projection.getUserId(), projection.getNickname(), projection.getTodayUsage(), projection.getMonthlyUsage(),
                projection.getSuccessCount(), projection.getFailureCount(), projection.getLastUsed());
        }
    }

    public record Log(Long id, LocalDateTime createdAt, Long userId, String nickname, String status,
                      int detectedFieldCount, long durationMs, String failureCode) {
        static Log from(OcrUsageLog log) {
            String status = log.isSuccess() ? "SUCCESS" : (log.getFailureCode() == null ? "PENDING" : "FAILED");
            return new Log(log.getId(), log.getCreatedAt(), log.getUser().getId(), log.getUser().getNickname(), status,
                log.getDetectedFieldCount(), log.getDurationMs(), log.getFailureCode());
        }
    }

    public static AdminPageResponse<Log> page(Page<OcrUsageLog> page) {
        return AdminPageResponse.from(page.map(Log::from));
    }
}
