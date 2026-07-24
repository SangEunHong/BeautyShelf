package com.beautyshelf.notification;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductExpirationInfo;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.EffectiveDeadlineBasis;
import com.beautyshelf.product.UsageDeadlinePolicy;
import com.beautyshelf.product.UsageStatus;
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
    String brand,
    String productName,
    String shadeName,
    String imageUrl,
    UsageStatus usageStatus,
    LocalDate targetDate,
    LocalDate expirationDate,
    LocalDate openedExpirationDate,
    LocalDate recommendedUseByDate,
    EffectiveDeadlineBasis effectiveDeadlineBasis,
    UsageDeadlinePolicy usageDeadlinePolicy,
    UsageDeadlineDecision usageDeadlineDecision,
    long dDay,
    LocalDateTime readAt,
    LocalDateTime createdAt
) {

    public static NotificationResponse from(Notification notification, ProductExpirationInfo expirationInfo) {
        Product product = notification.getProduct();
        ProductUnit unit = notification.getProductUnit();

        return new NotificationResponse(
            notification.getId(),
            notification.getProduct().getId(),
            notification.getProductUnit().getId(),
            notification.getNotificationType(),
            notification.getTitle(),
            notification.getMessage(),
            notification.isRead(),
            product.getBrand(),
            product.getProductName(),
            product.getShadeName(),
            product.getImageUrl(),
            unit.getUsageStatus(),
            notification.getTargetDate(),
            unit.getExpirationDate(),
            expirationInfo.openedExpirationDate(),
            expirationInfo.recommendedUseByDate(),
            expirationInfo.effectiveDeadlineBasis(),
            unit.getUsageDeadlinePolicy(),
            notification.getUsageDeadlineDecision(),
            expirationInfo.dDay(),
            notification.getReadAt(),
            notification.getCreatedAt()
        );
    }
}
