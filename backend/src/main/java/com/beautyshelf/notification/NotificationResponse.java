package com.beautyshelf.notification;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record NotificationResponse(
    Long id,
    Long productId,
    Long productUnitId,
    NotificationType notificationType,
    String title,
    String message,
    boolean read,
    LocalDate recommendedUseByDate,
    LocalDateTime readAt,
    LocalDateTime createdAt
) {

    public static NotificationResponse from(Notification notification, LocalDate recommendedUseByDate) {
        return new NotificationResponse(
            notification.getId(),
            notification.getProduct().getId(),
            notification.getProductUnit().getId(),
            notification.getNotificationType(),
            notification.getTitle(),
            notification.getMessage(),
            notification.isRead(),
            recommendedUseByDate,
            notification.getReadAt(),
            notification.getCreatedAt()
        );
    }
}
