-- Explicit operator decision after inspecting both systems; only one synthetic/test
-- or separately authorized actual attempt. No remote calls or users changes.
-- psql -v attempt_id=... -v action=confirm_enable|confirm_delete -f ...
-- Only returns the attempt to confirmation-only workflow, not automatic writes.
BEGIN;
WITH picked AS (
    UPDATE registration_attempt a
    SET state=CASE WHEN :'action'='confirm_enable' THEN 'LOCAL_COMMITTED' ELSE 'COMPENSATING' END,
        last_error=CASE WHEN :'action'='confirm_enable' THEN 'ENABLE_DISPATCHED_MANUAL_CONFIRM_ONLY' ELSE 'MANUAL_CONFIRM_ONLY' END,
        retry_count=0, next_attempt_at=clock_timestamp(), recovery_claim_until=NULL, updated_at=clock_timestamp()
    WHERE a.attempt_id=CAST(:'attempt_id' AS uuid) AND a.state='REVIEW_REQUIRED'
      AND a.keycloak_user_id IS NOT NULL
      AND (
        (:'action'='confirm_enable' AND a.last_error LIKE 'LOCAL_COMMITTED:%'
          AND EXISTS (SELECT 1 FROM users u WHERE u.keycloak_user_id=a.keycloak_user_id
                      AND lower(u.username)=lower(a.username) AND lower(u.email)=lower(a.email)))
        OR
        (:'action'='confirm_delete' AND (a.last_error LIKE 'CREATING:%' OR a.last_error LIKE 'COMPENSATING:%')
          AND NOT EXISTS (SELECT 1 FROM users u WHERE u.keycloak_user_id=a.keycloak_user_id))
      )
    RETURNING attempt_id
)
INSERT INTO registration_review_event(attempt_id,event_code,actor)
SELECT attempt_id, :'action', current_user FROM picked RETURNING attempt_id,event_code,observed_at;
COMMIT;
