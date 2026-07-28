ALTER TABLE email_verification_codes ADD COLUMN signup_valid_until DATETIME NULL AFTER verified_at;
CREATE INDEX idx_email_verification_signup_valid ON email_verification_codes (email, purpose, verified, used, signup_valid_until);
