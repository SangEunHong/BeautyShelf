ALTER TABLE users
    ADD COLUMN role VARCHAR(30) NOT NULL DEFAULT 'USER' AFTER login_type,
    ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' AFTER role,
    ADD COLUMN status_changed_at DATETIME NULL AFTER status,
    ADD COLUMN status_reason VARCHAR(255) NULL AFTER status_changed_at,
    ADD COLUMN withdrawn_at DATETIME NULL AFTER status_reason;

ALTER TABLE categories
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE AFTER display_order;

CREATE INDEX idx_users_created_at ON users (created_at);
CREATE INDEX idx_users_login_type_created_at ON users (login_type, created_at);
CREATE INDEX idx_users_status_created_at ON users (status, created_at);
