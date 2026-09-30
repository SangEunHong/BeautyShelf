ALTER TABLE products
    ADD COLUMN featured_product_unit_id BIGINT NULL AFTER image_product_id,
    ADD INDEX idx_products_featured_product_unit_id (featured_product_unit_id),
    ADD CONSTRAINT fk_products_featured_product_unit
        FOREIGN KEY (featured_product_unit_id) REFERENCES product_units (id) ON DELETE SET NULL;
