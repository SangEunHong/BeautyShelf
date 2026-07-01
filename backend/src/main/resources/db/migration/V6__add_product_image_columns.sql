ALTER TABLE products
    ADD COLUMN image_url VARCHAR(1000) NULL AFTER memo,
    ADD COLUMN image_source_type VARCHAR(30) NULL AFTER image_url,
    ADD COLUMN image_source_url VARCHAR(1000) NULL AFTER image_source_type,
    ADD COLUMN image_product_id VARCHAR(100) NULL AFTER image_source_url;
