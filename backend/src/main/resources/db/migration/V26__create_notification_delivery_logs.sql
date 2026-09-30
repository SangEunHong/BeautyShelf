CREATE TABLE notification_delivery_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_unit_id BIGINT NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    failure_reason VARCHAR(500),
    scheduled_at DATETIME NOT NULL,
    sent_at DATETIME,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_delivery_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_delivery_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_delivery_product_unit FOREIGN KEY (product_unit_id) REFERENCES product_units(id)
);
CREATE INDEX idx_delivery_created_at ON notification_delivery_logs (created_at);
CREATE INDEX idx_delivery_status_type ON notification_delivery_logs (status, notification_type);
