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
import java.time.LocalDate;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_unit_id", nullable = false)
    private ProductUnit productUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 30)
    private NotificationType notificationType;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "read_flag", nullable = false)
    private boolean read;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "usage_deadline_decision", length = 40)
    private UsageDeadlineDecision usageDeadlineDecision;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Notification() {
    }

    public Notification(
        User user,
        Product product,
        ProductUnit productUnit,
        NotificationType notificationType,
        LocalDate targetDate,
        String title,
        String message
    ) {
        this.user = user;
        this.product = product;
        this.productUnit = productUnit;
        this.notificationType = notificationType;
        this.targetDate = targetDate;
        this.title = title;
        this.message = message;
        this.read = false;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Product getProduct() {
        return product;
    }

    public ProductUnit getProductUnit() {
        return productUnit;
    }

    public NotificationType getNotificationType() {
        return notificationType;
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public boolean isRead() {
        return read;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public UsageDeadlineDecision getUsageDeadlineDecision() {
        return usageDeadlineDecision;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void markAsRead() {
        if (read) {
            return;
        }

        read = true;
        readAt = LocalDateTime.now();
    }

    public void recordUsageDeadlineDecision(UsageDeadlineDecision decision) {
        usageDeadlineDecision = decision;
        markAsRead();
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
