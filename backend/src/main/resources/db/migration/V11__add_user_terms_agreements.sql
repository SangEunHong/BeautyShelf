ALTER TABLE users
    ADD COLUMN terms_agreed BOOLEAN NOT NULL DEFAULT FALSE AFTER login_type,
    ADD COLUMN privacy_agreed BOOLEAN NOT NULL DEFAULT FALSE AFTER terms_agreed,
    ADD COLUMN marketing_agreed BOOLEAN NOT NULL DEFAULT FALSE AFTER privacy_agreed,
    ADD COLUMN terms_agreed_at DATETIME NULL AFTER marketing_agreed,
    ADD COLUMN privacy_agreed_at DATETIME NULL AFTER terms_agreed_at,
    ADD COLUMN marketing_agreed_at DATETIME NULL AFTER privacy_agreed_at;
