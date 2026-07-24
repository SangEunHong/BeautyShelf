ALTER TABLE acquisition_events
    ADD COLUMN counts_as_repurchase BOOLEAN NOT NULL DEFAULT FALSE AFTER event_type,
    ADD INDEX idx_acquisition_events_product_repurchase (product_id, event_type, counts_as_repurchase);

UPDATE acquisition_events
SET counts_as_repurchase = FALSE;
