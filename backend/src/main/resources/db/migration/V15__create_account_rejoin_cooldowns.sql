CREATE TABLE account_rejoin_cooldowns (
    id BIGINT NOT NULL AUTO_INCREMENT,
    identifier_type VARCHAR(30) NOT NULL,
    identifier_hash CHAR(64) NOT NULL,
    blocked_until DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_account_rejoin_cooldowns_identifier (identifier_type, identifier_hash),
    INDEX idx_account_rejoin_cooldowns_blocked_until (blocked_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
