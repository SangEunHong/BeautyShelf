package com.beautyshelf.notification;

import com.beautyshelf.product.ProductExpirationCalculator;
import com.beautyshelf.product.ProductExpirationInfo;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.user.UserNotificationSettingRepository;
import com.beautyshelf.user.UserNotificationSetting;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UserNotificationSettingRepository notificationSettingRepository;
    private final Clock clock;

    public NotificationService(
        NotificationRepository notificationRepository,
        ProductUnitRepository productUnitRepository,
        UserNotificationSettingRepository notificationSettingRepository,
        Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.productUnitRepository = productUnitRepository;
        this.notificationSettingRepository = notificationSettingRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Long> findEnabledUserIdsByAlertTime(LocalTime alertTime) {
        return notificationSettingRepository.findEnabledUserIdsByAlertTime(
            alertTime,
            UserNotificationSetting.DEFAULT_ALERT_TIME
        );
    }

    @Transactional
    public int generateDailyNotifications() {
        return generateNotifications(LocalDate.now(clock));
    }

    @Transactional
    public int generateNotifications(LocalDate baseDate) {
        List<ProductUnit> units = productUnitRepository.findByUsageStatusIn(List.of(
            UsageStatus.UNOPENED,
            UsageStatus.IN_USE
        ));
        return generateNotifications(units, baseDate);
    }

    @Transactional
    public int generateNotificationsForUser(Long userId, LocalDate baseDate) {
        List<ProductUnit> units = productUnitRepository.findByProductUserIdAndUsageStatusIn(
            userId,
            List.of(UsageStatus.UNOPENED, UsageStatus.IN_USE)
        );
        return generateNotifications(units, baseDate);
    }

    private int generateNotifications(List<ProductUnit> units, LocalDate baseDate) {
        int createdCount = 0;

        for (ProductUnit unit : units) {
            try {
                ProductExpirationInfo expirationInfo = ProductExpirationCalculator.calculate(unit, baseDate);
                Optional<NotificationType> notificationType = resolveNotificationType(
                    ChronoUnit.DAYS.between(baseDate, expirationInfo.recommendedUseByDate())
                );
                if (notificationType.isEmpty()) {
                    continue;
                }

                if (createIfNotExists(unit, notificationType.get(), expirationInfo.recommendedUseByDate())) {
                    createdCount++;
                }
            } catch (RuntimeException exception) {
                log.warn("Failed to generate notification for product unit {}.", unit.getId(), exception);
            }
        }

        return createdCount;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotifications(Long userId) {
        LocalDate baseDate = LocalDate.now(clock);

        return notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(userId)
            .stream()
            .map(notification -> toResponse(notification, baseDate))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getRecentNotifications(Long userId) {
        LocalDate baseDate = LocalDate.now(clock);

        return notificationRepository.findTop5ByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .map(notification -> toResponse(notification, baseDate))
            .toList();
    }

    @Transactional
    public NotificationResponse markAsRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
            .orElseThrow(NotificationNotFoundException::new);
        notification.markAsRead();

        return toResponse(notification, LocalDate.now(clock));
    }

    @Transactional
    public void markAllAsRead(Long userId) {
        notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(userId)
            .forEach(Notification::markAsRead);
    }

    private boolean createIfNotExists(
        ProductUnit unit,
        NotificationType notificationType,
        LocalDate recommendedUseByDate
    ) {
        if (notificationRepository.existsByProductUnitIdAndNotificationTypeAndTargetDate(
            unit.getId(),
            notificationType,
            recommendedUseByDate
        )) {
            return false;
        }

        try {
            notificationRepository.save(new Notification(
                unit.getProduct().getUser(),
                unit.getProduct(),
                unit,
                notificationType,
                recommendedUseByDate,
                title(notificationType),
                message(unit, notificationType, recommendedUseByDate)
            ));
            return true;
        } catch (DataIntegrityViolationException exception) {
            return false;
        }
    }

    private Optional<NotificationType> resolveNotificationType(long dDay) {
        if (dDay == 30) {
            return Optional.of(NotificationType.D_30);
        }
        if (dDay == 7) {
            return Optional.of(NotificationType.D_7);
        }
        if (dDay == 0) {
            return Optional.of(NotificationType.D_DAY);
        }
        return Optional.empty();
    }

    private NotificationResponse toResponse(Notification notification, LocalDate baseDate) {
        ProductExpirationInfo expirationInfo = ProductExpirationCalculator.calculate(notification.getProductUnit(), baseDate);
        return NotificationResponse.from(notification, expirationInfo);
    }

    private String title(NotificationType notificationType) {
        return switch (notificationType) {
            case D_90 -> "권장 사용일까지 90일 남았어요";
            case D_60 -> "권장 사용일까지 60일 남았어요";
            case D_30 -> "권장 사용일까지 30일 남았어요";
            case D_7 -> "권장 사용일까지 7일 남았어요";
            case D_DAY -> "오늘까지 사용하는 것이 좋아요";
            case EXPIRED -> "권장 사용일이 지났어요";
        };
    }

    private String message(ProductUnit unit, NotificationType notificationType, LocalDate recommendedUseByDate) {
        String productName = unit.getProduct().getProductName();
        String dateText = recommendedUseByDate.toString();

        if (notificationType == NotificationType.EXPIRED) {
            return productName + "의 권장 사용일(" + dateText + ")이 지났습니다.";
        }

        return productName + "은 " + dateText + "까지 사용하는 것을 권장합니다.";
    }
}
