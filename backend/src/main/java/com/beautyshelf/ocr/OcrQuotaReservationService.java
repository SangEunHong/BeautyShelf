package com.beautyshelf.ocr;

import com.beautyshelf.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OcrQuotaReservationService {
    private final OcrQuotaLockRepository lockRepository;
    private final OcrUsageLogRepository usageLogRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final int userMinuteLimit;
    private final int userDailyLimit;
    private final int globalDailyLimit;
    private final int globalMonthlyLimit;

    OcrQuotaReservationService(
        OcrQuotaLockRepository lockRepository,
        OcrUsageLogRepository usageLogRepository,
        UserRepository userRepository,
        Clock clock,
        @Value("${app.ocr.user-minute-limit:3}") int userMinuteLimit,
        @Value("${app.ocr.user-daily-limit:40}") int userDailyLimit,
        @Value("${app.ocr.global-daily-limit:200}") int globalDailyLimit,
        @Value("${app.ocr.global-monthly-limit:1500}") int globalMonthlyLimit
    ) {
        this.lockRepository = lockRepository;
        this.usageLogRepository = usageLogRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.userMinuteLimit = userMinuteLimit;
        this.userDailyLimit = userDailyLimit;
        this.globalDailyLimit = globalDailyLimit;
        this.globalMonthlyLimit = globalMonthlyLimit;
    }

    @Transactional
    public OcrUsageLog reserve(Long userId) {
        lockRepository.lockForReservation()
            .orElseThrow(() -> new IllegalStateException("OCR quota lock row is missing."));
        LocalDateTime now = LocalDateTime.now(clock);
        enforceLimits(userId, now);
        return usageLogRepository.saveAndFlush(new OcrUsageLog(
            userRepository.getReferenceById(userId), "GOOGLE_VISION", false,
            0, 0, null, now
        ));
    }

    private void enforceLimits(Long userId, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        long minuteCount = usageLogRepository.countByUserIdAndCreatedAtGreaterThanEqual(userId, now.minusMinutes(1));
        if (minuteCount >= userMinuteLimit) {
            throw new ProductOcrException(HttpStatus.TOO_MANY_REQUESTS, "OCR_RATE_LIMIT_EXCEEDED", "사진 자동입력을 너무 자주 사용하고 있습니다. 잠시 후 다시 시도해주세요.");
        }
        long userDailyCount = usageLogRepository.countByUserIdAndCreatedAtBetween(userId, dayStart, now);
        if (userDailyCount >= userDailyLimit) {
            throw new ProductOcrException(HttpStatus.TOO_MANY_REQUESTS, "OCR_DAILY_LIMIT_EXCEEDED", "오늘 사용할 수 있는 사진 자동입력 횟수를 모두 사용했습니다. 직접 입력하거나 내일 다시 이용해주세요.");
        }
        long globalDailyCount = usageLogRepository.countByCreatedAtBetween(dayStart, now);
        if (globalDailyCount >= globalDailyLimit) {
            throw new ProductOcrException(HttpStatus.TOO_MANY_REQUESTS, "OCR_GLOBAL_DAILY_LIMIT_EXCEEDED", "현재 사진 자동입력 사용량이 많습니다. 잠시 후 다시 이용해주세요.");
        }
        long globalMonthlyCount = usageLogRepository.countByCreatedAtBetween(monthStart, now);
        if (globalMonthlyCount >= globalMonthlyLimit) {
            throw new ProductOcrException(HttpStatus.TOO_MANY_REQUESTS, "OCR_GLOBAL_MONTHLY_LIMIT_EXCEEDED", "이번 달 사진 자동입력 사용량이 모두 소진되었습니다. 직접 입력하거나 다음 달 다시 이용해주세요.");
        }
    }
}
