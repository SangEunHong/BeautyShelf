ALTER TABLE product_units
    ADD COLUMN opened_date DATE NULL AFTER registered_date;

CREATE TABLE product_status_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_unit_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    from_status VARCHAR(30) NOT NULL,
    to_status VARCHAR(30) NOT NULL,
    changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_product_status_logs_unit_id (product_unit_id),
    INDEX idx_product_status_logs_user_id (user_id),
    CONSTRAINT fk_product_status_logs_unit FOREIGN KEY (product_unit_id) REFERENCES product_units (id) ON DELETE CASCADE,
    CONSTRAINT fk_product_status_logs_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
