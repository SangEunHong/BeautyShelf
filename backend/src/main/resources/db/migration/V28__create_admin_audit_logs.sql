CREATE TABLE admin_audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    actor_name VARCHAR(100) NOT NULL,
    actor_email VARCHAR(255) NOT NULL,
    area VARCHAR(30) NOT NULL,
    action VARCHAR(100) NOT NULL,
    target VARCHAR(255) NOT NULL,
    detail VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_admin_audit_created_at (created_at),
    INDEX idx_admin_audit_area (area)
);
