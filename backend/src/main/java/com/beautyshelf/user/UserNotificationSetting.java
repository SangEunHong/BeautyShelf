package com.beautyshelf.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "user_notification_settings")
public class UserNotificationSetting {

    public static final boolean DEFAULT_EXPIRY_ALERT_ENABLED = true;
    public static final int DEFAULT_EXPIRY_ALERT_DAYS = 30;
    public static final boolean DEFAULT_EXPIRED_ALERT_ENABLED = true;
    public static final boolean DEFAULT_CHATBOT_ALERT_ENABLED = false;
    public static final LocalTime DEFAULT_ALERT_TIME = LocalTime.of(7, 0);
    public static final int MIN_EXPIRY_ALERT_DAYS = 1;
    public static final int MAX_EXPIRY_ALERT_DAYS = 365;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "expiry_alert_enabled", nullable = false)
    private boolean expiryAlertEnabled;

    @Column(name = "expiry_alert_days", nullable = false)
    private int expiryAlertDays;

    @Column(name = "alert_time", nullable = false)
    private LocalTime alertTime;

    @Column(name = "expired_alert_enabled", nullable = false)
    private boolean expiredAlertEnabled;

    @Column(name = "chatbot_alert_enabled", nullable = false)
    private boolean chatbotAlertEnabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected UserNotificationSetting() {
    }

    public UserNotificationSetting(User user) {
        this.user = user;
        expiryAlertEnabled = DEFAULT_EXPIRY_ALERT_ENABLED;
        expiryAlertDays = DEFAULT_EXPIRY_ALERT_DAYS;
        alertTime = DEFAULT_ALERT_TIME;
        expiredAlertEnabled = DEFAULT_EXPIRED_ALERT_ENABLED;
        chatbotAlertEnabled = DEFAULT_CHATBOT_ALERT_ENABLED;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public boolean isExpiryAlertEnabled() {
        return expiryAlertEnabled;
    }

    public int getExpiryAlertDays() {
        return expiryAlertDays;
    }

    public LocalTime getAlertTime() {
        return alertTime;
    }

    public boolean isExpiredAlertEnabled() {
        return expiredAlertEnabled;
    }

    public boolean isChatbotAlertEnabled() {
        return chatbotAlertEnabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void update(
        boolean expiryAlertEnabled,
        int expiryAlertDays,
        LocalTime alertTime,
        boolean expiredAlertEnabled,
        boolean chatbotAlertEnabled
    ) {
        validateExpiryAlertDays(expiryAlertDays);
        this.expiryAlertEnabled = expiryAlertEnabled;
        this.expiryAlertDays = expiryAlertDays;
        this.alertTime = alertTime;
        this.expiredAlertEnabled = expiredAlertEnabled;
        this.chatbotAlertEnabled = chatbotAlertEnabled;
    }

    public static void validateExpiryAlertDays(int expiryAlertDays) {
        if (expiryAlertDays < MIN_EXPIRY_ALERT_DAYS || expiryAlertDays > MAX_EXPIRY_ALERT_DAYS) {
            throw new IllegalArgumentException("expiryAlertDays must be between 1 and 365.");
        }
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
