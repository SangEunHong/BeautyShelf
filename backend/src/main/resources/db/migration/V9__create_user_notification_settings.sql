CREATE TABLE user_notification_settings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    expiry_alert_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    expiry_alert_days INT NOT NULL DEFAULT 30,
    expired_alert_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    chatbot_alert_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_notification_settings_user_id (user_id),
    INDEX idx_user_notification_settings_user_id (user_id),
    CONSTRAINT fk_user_notification_settings_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
