package com.beautyshelf.notification;

import com.beautyshelf.product.EffectiveDeadlineBasis;
import com.beautyshelf.product.ProductExpirationCalculator;
import com.beautyshelf.product.ProductExpirationInfo;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageDeadlinePolicy;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.user.UserNotificationSetting;
import com.beautyshelf.user.UserNotificationSettingRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryLogRepository deliveryLogRepository;
    private final ProductUnitRepository productUnitRepository;
    private final UserNotificationSettingRepository notificationSettingRepository;
    private final Clock clock;

    @Autowired
    public NotificationService(
        NotificationRepository notificationRepository,
        NotificationDeliveryLogRepository deliveryLogRepository,
        ProductUnitRepository productUnitRepository,
        UserNotificationSettingRepository notificationSettingRepository,
        Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.deliveryLogRepository = deliveryLogRepository;
        this.productUnitRepository = productUnitRepository;
        this.notificationSettingRepository = notificationSettingRepository;
        this.clock = clock;
    }

    public NotificationService(
        NotificationRepository notificationRepository,
        ProductUnitRepository productUnitRepository,
        UserNotificationSettingRepository notificationSettingRepository,
        Clock clock
    ) {
        this(notificationRepository, null, productUnitRepository, notificationSettingRepository, clock);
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
        return generateNotifications(productUnitRepository.findByUsageStatusIn(List.of(
            UsageStatus.UNOPENED,
            UsageStatus.IN_USE
        )), baseDate);
    }

    @Transactional
    public int generateNotificationsForUser(Long userId, LocalDate baseDate) {
        return generateNotifications(productUnitRepository.findByProductUserIdAndUsageStatusIn(
            userId,
            List.of(UsageStatus.UNOPENED, UsageStatus.IN_USE)
        ), baseDate);
    }

    private int generateNotifications(List<ProductUnit> units, LocalDate baseDate) {
        int createdCount = 0;
        for (ProductUnit unit : units) {
            try {
                ProductExpirationInfo expirationInfo = ProductExpirationCalculator.calculate(unit, baseDate);
                Optional<NotificationType> notificationType = resolveNotificationType(unit, expirationInfo, baseDate);
                if (notificationType.isEmpty() || !isNotificationEnabled(unit, notificationType.get())) {
                    continue;
                }
                if (createIfNotExists(unit, notificationType.get(), expirationInfo, baseDate)) {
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
        return notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(userId).stream()
            .map(notification -> toResponse(notification, baseDate))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getRecentNotifications(Long userId) {
        LocalDate baseDate = LocalDate.now(clock);
        return notificationRepository.findTop5ByUserIdOrderByCreatedAtDesc(userId).stream()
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
        notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(userId).forEach(Notification::markAsRead);
    }

    @Transactional
    public NotificationResponse decideUsageDeadline(
        Long userId,
        Long notificationId,
        UsageDeadlinePolicy policy
    ) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
            .orElseThrow(NotificationNotFoundException::new);
        if (notification.getNotificationType() != NotificationType.OPEN_AFTER_EXPIRY_DECISION) {
            throw new IllegalArgumentException("This notification does not require a usage deadline decision.");
        }

        ProductUnit unit = notification.getProductUnit();
        if (unit.getUsageStatus() != UsageStatus.UNOPENED && unit.getUsageStatus() != UsageStatus.IN_USE) {
            throw new IllegalStateException("Completed product units cannot change their usage deadline.");
        }
        if (policy == UsageDeadlinePolicy.EXPIRATION_DATE) {
            ProductExpirationInfo expirationInfo = ProductExpirationCalculator.calculate(unit, LocalDate.now(clock));
            if (unit.getUsageDeadlinePolicy() != UsageDeadlinePolicy.EXPIRATION_DATE
                && expirationInfo.effectiveDeadlineBasis() != EffectiveDeadlineBasis.OPENED_EXPIRATION_DATE) {
                throw new IllegalStateException("This product unit cannot switch to its expiration date.");
            }
            unit.useUntilExpiration();
        } else {
            unit.useRecommendedDate();
        }

        notification.recordUsageDeadlineDecision(policy == UsageDeadlinePolicy.EXPIRATION_DATE
            ? UsageDeadlineDecision.CONTINUE_UNTIL_EXPIRATION
            : UsageDeadlineDecision.KEEP_RECOMMENDED_DATE);
        return toResponse(notification, LocalDate.now(clock));
    }

    private boolean createIfNotExists(
        ProductUnit unit,
        NotificationType notificationType,
        ProductExpirationInfo expirationInfo,
        LocalDate baseDate
    ) {
        LocalDate targetDate = expirationInfo.recommendedUseByDate();
        if (notificationRepository.existsByProductUnitIdAndNotificationTypeAndTargetDate(
            unit.getId(), notificationType, targetDate
        )) {
            return false;
        }
        try {
            String message = message(unit, notificationType, expirationInfo, baseDate);
            Notification notification = notificationRepository.saveAndFlush(new Notification(
                unit.getProduct().getUser(),
                unit.getProduct(),
                unit,
                notificationType,
                targetDate,
                message,
                message
            ));
            if (deliveryLogRepository != null) {
                LocalDateTime deliveredAt = LocalDateTime.now(clock);
                NotificationDeliveryLog deliveryLog = new NotificationDeliveryLog(
                    unit.getProduct().getUser(), unit.getProduct(), unit, notificationType,
                    NotificationDeliveryChannel.IN_APP, deliveredAt
                );
                deliveryLog.markSuccess(deliveredAt);
                deliveryLogRepository.save(deliveryLog);
            }
            return true;
        } catch (DataIntegrityViolationException exception) {
            return false;
        }
    }

    private Optional<NotificationType> resolveNotificationType(
        ProductUnit unit,
        ProductExpirationInfo expirationInfo,
        LocalDate baseDate
    ) {
        if (isExpirationDatePast(unit, baseDate)) {
            return Optional.of(NotificationType.EXPIRED);
        }
        if (expirationInfo.dDay() < 0) {
            return Optional.of(isOpenAfterExpiryDecision(unit, expirationInfo)
                ? NotificationType.OPEN_AFTER_EXPIRY_DECISION
                : NotificationType.EXPIRED);
        }
        return switch ((int) expirationInfo.dDay()) {
            case 90 -> Optional.of(NotificationType.D_90);
            case 60 -> Optional.of(NotificationType.D_60);
            case 30 -> Optional.of(NotificationType.D_30);
            case 7 -> Optional.of(NotificationType.D_7);
            case 0 -> Optional.of(NotificationType.D_DAY);
            default -> Optional.empty();
        };
    }

    private boolean isOpenAfterExpiryDecision(ProductUnit unit, ProductExpirationInfo expirationInfo) {
        return expirationInfo.effectiveDeadlineBasis() == EffectiveDeadlineBasis.OPENED_EXPIRATION_DATE
            && unit.getExpirationDate() != null
            && unit.getExpirationDate().isAfter(expirationInfo.recommendedUseByDate());
    }

    private boolean isExpirationDatePast(ProductUnit unit, LocalDate baseDate) {
        return unit.getExpirationDate() != null && unit.getExpirationDate().isBefore(baseDate);
    }

    private boolean isNotificationEnabled(ProductUnit unit, NotificationType notificationType) {
        Optional<UserNotificationSetting> setting = notificationSettingRepository.findByUserId(unit.getProduct().getUser().getId());
        if (setting.isEmpty()) {
            return true;
        }
        boolean afterDeadline = notificationType == NotificationType.EXPIRED
            || notificationType == NotificationType.OPEN_AFTER_EXPIRY_DECISION;
        return afterDeadline ? setting.get().isExpiredAlertEnabled() : setting.get().isExpiryAlertEnabled();
    }

    private NotificationResponse toResponse(Notification notification, LocalDate baseDate) {
        return NotificationResponse.from(
            notification,
            ProductExpirationCalculator.calculate(notification.getProductUnit(), baseDate)
        );
    }

    private String message(
        ProductUnit unit,
        NotificationType notificationType,
        ProductExpirationInfo expirationInfo,
        LocalDate baseDate
    ) {
        String brand = unit.getProduct().getBrand();
        String name = unit.getProduct().getProductName();
        String productLabel = brand == null || brand.isBlank() ? name : brand + " " + name;
        String deadlineType = notificationType == NotificationType.OPEN_AFTER_EXPIRY_DECISION
            ? "개봉 후 사용기한"
            : notificationType == NotificationType.EXPIRED && isExpirationDatePast(unit, baseDate)
            ? "유통기한"
            : expirationInfo.effectiveDeadlineBasis() == EffectiveDeadlineBasis.OPENED_EXPIRATION_DATE
            ? "개봉 후 사용기한"
            : "유통기한";

        if (notificationType == NotificationType.EXPIRED && isExpirationDatePast(unit, baseDate)) {
            return productLabel + "의 유통기한이 지났습니다. 제품 상태를 확인해 주세요.";
        }

        if (expirationInfo.dDay() > 0) {
            return productLabel + "의 " + deadlineType + "까지 " + expirationInfo.dDay() + "일 남았습니다.";
        }
        if (expirationInfo.dDay() == 0) {
            String message = productLabel + "의 " + deadlineType + "이 오늘까지입니다.";
            return notificationType == NotificationType.OPEN_AFTER_EXPIRY_DECISION
                ? message + " 적용할 기한을 선택해 주세요."
                : message;
        }
        String message = productLabel + "의 " + deadlineType + "이 지났습니다.";
        return notificationType == NotificationType.OPEN_AFTER_EXPIRY_DECISION
            ? message + " 적용할 기한을 선택해 주세요."
            : notificationType == NotificationType.EXPIRED && isExpirationDatePast(unit, baseDate)
            ? message + " 제품 상태를 확인해 주세요."
            : message;
    }
}
