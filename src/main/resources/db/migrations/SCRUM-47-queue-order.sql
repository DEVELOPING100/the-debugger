-- SCRUM-47: run once on the shared Neon database when this change is merged.
-- Adds each request's place in line. Existing requests keep their order
-- because the new column starts as their join time.
ALTER TABLE help_requests ADD COLUMN queue_order TIMESTAMP;
UPDATE help_requests SET queue_order = time_joined;
ALTER TABLE help_requests ALTER COLUMN queue_order SET NOT NULL;
ALTER TABLE help_requests ALTER COLUMN queue_order SET DEFAULT NOW();
