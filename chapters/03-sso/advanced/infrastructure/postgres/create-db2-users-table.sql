-- 为app-b的db2数据库创建users表
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    keycloak_user_id VARCHAR(36) UNIQUE
);

-- 创建索引以提高查询性能
CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_users_keycloak_id ON users(keycloak_user_id);

-- Additive migration: apply once to each application's actual database/schema.
-- Does not change, delete or deduplicate existing users.
CREATE TABLE IF NOT EXISTS registration_attempt (
    attempt_id UUID PRIMARY KEY,
    ownership_token UUID UNIQUE NOT NULL,
    app_owner VARCHAR(32) NOT NULL,
    keycloak_target TEXT NOT NULL,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL,
    state VARCHAR(32) NOT NULL CHECK (state IN
        ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED','COMPLETED','COMPENSATED','REJECTED','REVIEW_REQUIRED')),
    keycloak_user_id TEXT,
    retry_count INT NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
    last_error VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    recovery_claim_until TIMESTAMPTZ,
    review_observation VARCHAR(100),
    review_checked_at TIMESTAMPTZ
);
-- One unresolved reservation per identity in the local DB (also works when A/B share it).
CREATE UNIQUE INDEX IF NOT EXISTS uq_registration_pending_username
    ON registration_attempt (lower(username))
    WHERE state IN ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED','REVIEW_REQUIRED');
CREATE UNIQUE INDEX IF NOT EXISTS uq_registration_pending_email
    ON registration_attempt (lower(email))
    WHERE state IN ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED','REVIEW_REQUIRED');
CREATE INDEX IF NOT EXISTS idx_registration_recovery
    ON registration_attempt (app_owner, next_attempt_at)
    WHERE state IN ('RESERVED','CREATING','COMPENSATING','LOCAL_COMMITTED');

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
