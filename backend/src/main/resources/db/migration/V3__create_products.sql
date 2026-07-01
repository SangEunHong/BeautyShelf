CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    product_type VARCHAR(30) NOT NULL,
    brand VARCHAR(100),
    product_name VARCHAR(255) NOT NULL,
    shade_name VARCHAR(100),
    period_after_opening_months INT,
    default_price DECIMAL(12, 2),
    default_storage_location VARCHAR(100),
    memo TEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_products_user_id (user_id),
    INDEX idx_products_category_id (category_id),
    CONSTRAINT fk_products_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE product_units (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    expiration_date DATE NOT NULL,
    registered_date DATE NOT NULL,
    usage_status VARCHAR(30) NOT NULL,
    storage_location VARCHAR(100),
    memo TEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_product_units_product_id (product_id),
    INDEX idx_product_units_usage_status (usage_status),
    CONSTRAINT fk_product_units_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
