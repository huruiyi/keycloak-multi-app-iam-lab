-- DDL-only follow-up to v2. Apply to each actual journal schema while registration is paused.
ALTER TABLE registration_attempt ADD COLUMN IF NOT EXISTS recovery_claim_until TIMESTAMPTZ;
