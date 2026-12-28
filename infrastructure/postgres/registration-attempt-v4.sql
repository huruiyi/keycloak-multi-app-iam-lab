-- DDL-only follow-up to v3. No user or journal row is modified.
ALTER TABLE registration_attempt ADD COLUMN IF NOT EXISTS review_observation VARCHAR(100);
ALTER TABLE registration_attempt ADD COLUMN IF NOT EXISTS review_checked_at TIMESTAMPTZ;
CREATE TABLE IF NOT EXISTS registration_review_event (
    event_id BIGSERIAL PRIMARY KEY,
    attempt_id UUID NOT NULL REFERENCES registration_attempt(attempt_id),
    event_code VARCHAR(100) NOT NULL,
    actor TEXT NOT NULL,
    observed_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS idx_registration_review_event_attempt ON registration_review_event(attempt_id,observed_at);
CREATE INDEX IF NOT EXISTS idx_registration_review_due ON registration_attempt(app_owner,next_attempt_at)
    WHERE state='REVIEW_REQUIRED';
