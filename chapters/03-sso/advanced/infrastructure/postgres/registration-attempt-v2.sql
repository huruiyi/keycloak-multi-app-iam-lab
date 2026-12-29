-- Deploy only with registration paused and all old app instances stopped.
-- DDL only; no existing rows/users changed. Apply explicitly to each schema.
BEGIN;
ALTER TABLE registration_attempt DROP CONSTRAINT IF EXISTS registration_attempt_state_check;
ALTER TABLE registration_attempt ADD CONSTRAINT registration_attempt_state_check
    CHECK (state IN ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED','COMPLETED',
                     'COMPENSATED','REJECTED','REVIEW_REQUIRED'));
DROP INDEX IF EXISTS uq_registration_pending_username;
DROP INDEX IF EXISTS uq_registration_pending_email;
DROP INDEX IF EXISTS idx_registration_recovery;
CREATE UNIQUE INDEX uq_registration_pending_username ON registration_attempt(lower(username))
    WHERE state IN ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED','REVIEW_REQUIRED');
CREATE UNIQUE INDEX uq_registration_pending_email ON registration_attempt(lower(email))
    WHERE state IN ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED','REVIEW_REQUIRED');
CREATE INDEX idx_registration_recovery ON registration_attempt(app_owner,next_attempt_at)
    WHERE state IN ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED');
COMMIT;
