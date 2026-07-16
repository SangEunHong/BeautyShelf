ALTER TABLE user_notification_settings
    ADD COLUMN alert_time TIME NOT NULL DEFAULT '07:00:00' AFTER expiry_alert_days;

ALTER TABLE notifications
    ADD COLUMN target_date DATE NULL AFTER notification_type;

UPDATE notifications notification
JOIN product_units product_unit ON product_unit.id = notification.product_unit_id
SET notification.target_date = product_unit.expiration_date
WHERE notification.target_date IS NULL;

ALTER TABLE notifications
    MODIFY COLUMN target_date DATE NOT NULL,
    DROP INDEX uk_notifications_unit_type,
    ADD UNIQUE KEY uk_notifications_unit_type_target_date (
        product_unit_id,
        notification_type,
        target_date
    );
