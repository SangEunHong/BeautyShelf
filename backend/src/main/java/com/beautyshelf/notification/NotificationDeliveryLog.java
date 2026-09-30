package com.beautyshelf.notification;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "notification_delivery_logs")
public class NotificationDeliveryLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "product_unit_id", nullable = false)
    private ProductUnit productUnit;
    @Enumerated(EnumType.STRING) @Column(name = "notification_type", nullable = false, length = 40)
    private NotificationType notificationType;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private NotificationDeliveryChannel channel;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private NotificationDeliveryStatus status;
    @Column(name = "failure_reason", length = 500)
    private String failureReason;
    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;
    @Column(name = "sent_at")
    private LocalDateTime sentAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected NotificationDeliveryLog() { }

    public NotificationDeliveryLog(User user, Product product, ProductUnit productUnit,
        NotificationType notificationType, NotificationDeliveryChannel channel,
        LocalDateTime scheduledAt) {
        this.user = user;
        this.product = product;
        this.productUnit = productUnit;
        this.notificationType = notificationType;
        this.channel = channel;
        this.status = NotificationDeliveryStatus.PENDING;
        this.scheduledAt = scheduledAt;
    }

    public void markSuccess(LocalDateTime sentAt) {
        status = NotificationDeliveryStatus.SUCCESS;
        this.sentAt = sentAt;
        failureReason = null;
    }

    public void markFailed(String reason, LocalDateTime failedAt) {
        status = NotificationDeliveryStatus.FAILED;
        failureReason = reason == null ? "알 수 없는 발송 오류" : reason;
        sentAt = failedAt;
    }

    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
    public Long getId() { return id; }
    public User getUser() { return user; }
    public Product getProduct() { return product; }
    public ProductUnit getProductUnit() { return productUnit; }
    public NotificationType getNotificationType() { return notificationType; }
    public NotificationDeliveryChannel getChannel() { return channel; }
    public NotificationDeliveryStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public LocalDateTime getScheduledAt() { return scheduledAt; }
    public LocalDateTime getSentAt() { return sentAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
