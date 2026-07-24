CREATE TABLE acquisition_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    event_type VARCHAR(30) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_acquisition_events_product_id (product_id),
    INDEX idx_acquisition_events_product_type (product_id, event_type),
    CONSTRAINT fk_acquisition_events_product
        FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE product_units
    ADD COLUMN acquisition_event_id BIGINT NULL AFTER product_id,
    ADD INDEX idx_product_units_acquisition_event_id (acquisition_event_id);

INSERT INTO acquisition_events (product_id, event_type, created_at)
SELECT product.id, 'LEGACY', product.created_at
FROM products product
WHERE EXISTS (
    SELECT 1
    FROM product_units unit
    WHERE unit.product_id = product.id
);

UPDATE product_units unit
JOIN acquisition_events event
    ON event.product_id = unit.product_id
    AND event.event_type = 'LEGACY'
SET unit.acquisition_event_id = event.id
WHERE unit.acquisition_event_id IS NULL;

ALTER TABLE product_units
    MODIFY COLUMN acquisition_event_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_product_units_acquisition_event
        FOREIGN KEY (acquisition_event_id) REFERENCES acquisition_events (id) ON DELETE CASCADE;
