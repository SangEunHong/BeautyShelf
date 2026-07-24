UPDATE acquisition_events
SET event_type = 'ADDITIONAL'
WHERE event_type = 'REPURCHASE';
