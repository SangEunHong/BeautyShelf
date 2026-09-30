package com.beautyshelf.notification;

import com.beautyshelf.common.api.AdminPageResponse;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;

public record AdminNotificationDeliveryResponse(Long id, String memberName, String memberEmail,
    String productName, String brand, NotificationType notificationType,
    NotificationDeliveryChannel channel, NotificationDeliveryStatus status, String failureReason,
    LocalDateTime scheduledAt, LocalDateTime sentAt, LocalDateTime createdAt) {
    static AdminNotificationDeliveryResponse from(NotificationDeliveryLog log) {
        return new AdminNotificationDeliveryResponse(log.getId(), log.getUser().getNickname(), log.getUser().getEmail(),
            log.getProduct().getProductName(), log.getProduct().getBrand(), log.getNotificationType(),
            log.getChannel(), log.getStatus(), log.getFailureReason(), log.getScheduledAt(), log.getSentAt(), log.getCreatedAt());
    }
    public record Summary(long scheduledToday, long success, long failed, long total,
        Map<NotificationType, TypeSummary> byType) {
        static Summary from(List<NotificationDeliveryLog> logs, LocalDateTime dayStart, LocalDateTime dayEnd) {
            long scheduled = logs.stream().filter(log -> !log.getScheduledAt().isBefore(dayStart) && log.getScheduledAt().isBefore(dayEnd)).count();
            long success = logs.stream().filter(log -> log.getStatus() == NotificationDeliveryStatus.SUCCESS).count();
            long failed = logs.stream().filter(log -> log.getStatus() == NotificationDeliveryStatus.FAILED).count();
            Map<NotificationType, TypeSummary> result = new EnumMap<>(NotificationType.class);
            for (NotificationType type : NotificationType.values()) {
                long total = logs.stream().filter(log -> log.getNotificationType() == type).count();
                long ok = logs.stream().filter(log -> log.getNotificationType() == type && log.getStatus() == NotificationDeliveryStatus.SUCCESS).count();
                long bad = logs.stream().filter(log -> log.getNotificationType() == type && log.getStatus() == NotificationDeliveryStatus.FAILED).count();
                result.put(type, new TypeSummary(total, ok, bad));
            }
            return new Summary(scheduled, success, failed, logs.size(), result);
        }
    }
    public record TypeSummary(long total, long success, long failed) { }
    static AdminPageResponse<AdminNotificationDeliveryResponse> page(Page<NotificationDeliveryLog> page) {
        return AdminPageResponse.from(page.map(AdminNotificationDeliveryResponse::from));
    }
}
