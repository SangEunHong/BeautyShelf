CREATE TABLE kakao_account_link_attempts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    provider_user_id VARCHAR(100) NOT NULL,
    verification_code_id BIGINT NULL,
    email_verified_at DATETIME NULL,
    expires_at DATETIME NOT NULL,
    consumed_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_kakao_account_link_token (token_hash),
    INDEX idx_kakao_account_link_user (user_id),
    CONSTRAINT fk_kakao_account_link_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_kakao_account_link_code FOREIGN KEY (verification_code_id) REFERENCES email_verification_codes (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
