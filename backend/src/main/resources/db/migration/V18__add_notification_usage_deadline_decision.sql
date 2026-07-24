ALTER TABLE notifications
    ADD COLUMN usage_deadline_decision VARCHAR(40) NULL AFTER read_at;
