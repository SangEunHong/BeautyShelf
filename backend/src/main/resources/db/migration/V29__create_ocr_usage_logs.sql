CREATE TABLE ocr_usage_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    provider VARCHAR(30) NOT NULL,
    success BOOLEAN NOT NULL,
    detected_field_count INT NOT NULL,
    duration_ms BIGINT NOT NULL,
    failure_code VARCHAR(60),
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_ocr_usage_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_ocr_usage_user_created ON ocr_usage_logs (user_id, created_at);
CREATE INDEX idx_ocr_usage_created ON ocr_usage_logs (created_at);
