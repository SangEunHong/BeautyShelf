ALTER TABLE product_units
    ADD COLUMN usage_deadline_policy VARCHAR(30) NOT NULL DEFAULT 'RECOMMENDED_DATE' AFTER usage_status,
    ADD COLUMN usage_deadline_selected_at DATETIME NULL AFTER usage_deadline_policy;
