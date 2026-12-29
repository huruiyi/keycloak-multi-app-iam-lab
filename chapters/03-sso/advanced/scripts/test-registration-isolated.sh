#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
version=26.8.4
if [[ "${KEYCLOAK_LAB_VERSION:-$version}" != "$version" ]]; then
  echo "The registration lab requires Keycloak $version" >&2
  exit 2
fi
project="registration-lab-$(date +%s)-$$-$RANDOM"
# Do not accept overrides from a deployment Compose file, environment file or project.
compose=(docker compose --env-file /dev/null -p "$project" -f infrastructure/registration-lab/compose.yml)
if [[ -n "${REGISTRATION_EVIDENCE_DIR:-}" ]]; then
  evidence="$REGISTRATION_EVIDENCE_DIR"
else
  runtime="${SSO_SLO_RUNTIME_DIR:-$(mktemp -d "${TMPDIR:-/tmp}/keycloak-sso-slo-lab.XXXXXXXX")}"
  evidence="$runtime/registration-lab-evidence/$(date -u +%Y%m%dT%H%M%SZ)-$$"
fi
mkdir -p "$(dirname "$evidence")"
mkdir "$evidence" || { echo "Evidence directory already exists; refusing to overwrite"; exit 2; }
export REGISTRATION_EVIDENCE_DIR="$(cd "$evidence" && pwd)"
evidence="$REGISTRATION_EVIDENCE_DIR"
printf 'project=%s\nkeycloak_requested=%s\ncommit=%s\nstarted_utc=%s\n' "$project" "$version" \
  "$(git rev-parse HEAD)" "$(date -u +%FT%TZ)" > "$evidence/environment.txt"
git status --porcelain --untracked-files=no > "$evidence/tracked-worktree-status.txt"
docker version > "$evidence/docker-version.txt"
docker compose version > "$evidence/compose-version.txt"
# Guard against even a project-name collision, before installing cleanup.
for kind in container volume network; do
  case "$kind" in
    container) existing=$(docker ps -aq --filter "label=com.docker.compose.project=$project") ;;
    volume|network) existing=$(docker "$kind" ls -q --filter "label=com.docker.compose.project=$project") ;;
  esac
  test -z "$existing" || { echo "Project already exists: $project"; exit 2; }
done
touch "$evidence/run-start"
cleanup() {
  rc=$?
  trap - EXIT
  set +e
  for app in app-a app-b; do
    for report in "backend/$app"/target/surefire-reports/*; do
      if [[ -f "$report" && "$report" -nt "$evidence/run-start" ]]; then
        mkdir -p "$evidence/$app/surefire-reports" || rc=1
        cp "$report" "$evidence/$app/surefire-reports/" || rc=1
      fi
    done
  done
  "${compose[@]}" logs --no-color postgres keycloak app-a app-b fault-proxy > "$evidence/services.log" 2>&1 || true
  "${compose[@]}" down -v --remove-orphans > "$evidence/cleanup.log" 2>&1 || rc=1
  {
    docker ps -aq --filter "label=com.docker.compose.project=$project" || rc=1
    docker volume ls -q --filter "label=com.docker.compose.project=$project" || rc=1
    docker network ls -q --filter "label=com.docker.compose.project=$project" || rc=1
  } > "$evidence/remaining-resources.txt"
  test ! -s "$evidence/remaining-resources.txt" || rc=1
  printf 'finished_utc=%s\nexit_code=%s\n' "$(date -u +%FT%TZ)" "$rc" > "$evidence/result.txt"
  echo "Isolated project $project exit=$rc; evidence=$evidence"
  exit "$rc"
}
trap cleanup EXIT
# Avoid attributing old Surefire XML to a failed new run.
for app in app-a app-b; do
  if test -d "backend/$app/target/surefire-reports"; then
    mkdir -p "$evidence/prior-build/$app"
    cp -R "backend/$app/target/surefire-reports" "$evidence/prior-build/$app/"
  fi
done
psql_lab() {
  "${compose[@]}" exec -T postgres psql -X -v ON_ERROR_STOP=1 -U reglab -d registration_lab "$@"
}
verify() {
  "${compose[@]}" run --rm --no-deps verifier python /lab/verify.py "$@"
}
echo "Isolated project: $project; Keycloak $version"
"${compose[@]}" up -d --wait postgres keycloak fault-proxy
verify setup | tee "$evidence/profile.log"
"${compose[@]}" run --rm --no-deps tests | tee "$evidence/maven.log"
test -s backend/app-a/target/app-a-1.0.0.jar
test -s backend/app-b/target/app-b-1.0.0.jar
# Require executed real JUnit suites and zero skipped/failed/error cases.
verify verify-reports | tee "$evidence/surefire-summary.log"
"${compose[@]}" up -d --no-deps app-a app-b
verify race | tee "$evidence/race.log"
psql_lab -At -F $'\t' > "$evidence/db-users.tsv" <<'SQL'
SELECT 'app-a', username, email, keycloak_user_id, password LIKE '$2%' FROM app_a.users
UNION ALL
SELECT 'app-b', username, email, keycloak_user_id, password LIKE '$2%' FROM app_b.users;
SQL
psql_lab -At -F $'\t' > "$evidence/db-journal.tsv" <<'SQL'
SELECT 'app-a', username, email, state, coalesce(keycloak_user_id,'') FROM app_a.registration_attempt
UNION ALL
SELECT 'app-b', username, email, state, coalesce(keycloak_user_id,'') FROM app_b.registration_attempt;
SQL
verify verify-db | tee "$evidence/db-verification.log"
verify replay | tee "$evidence/replay.log"
verify browser | tee "$evidence/browser.log"
# Test actual restarts with applications stopped while creating durable fixtures.
# Only the generated lab namespace is ever queried or altered.
snapshot_users() {
  psql_lab -Atc "SELECT 'a',username,email,keycloak_user_id FROM app_a.users UNION ALL SELECT 'b',username,email,keycloak_user_id FROM app_b.users ORDER BY 1,2"
}
# Execute the actual operator SQL against synthetic fixtures with both apps stopped.
"${compose[@]}" stop app-a app-b
verify review-fixture | psql_lab > "$evidence/review-seed.log"
verify review-commands > "$evidence/review-commands.txt"
while read -r schema attempt action; do
  case "$schema:$action" in
    app_a:confirm_enable|app_a:confirm_delete|app_b:confirm_enable|app_b:confirm_delete) ;;
    *) exit 2 ;;
  esac
  "${compose[@]}" exec -T -e "PGOPTIONS=-c search_path=$schema" postgres psql -X -v ON_ERROR_STOP=1 \
    -U reglab -d registration_lab -v "attempt_id=$attempt" -v "action=$action" \
    -f /lab-schema/registration-review-confirm.sql >> "$evidence/review-script.log" < /dev/null
done < "$evidence/review-commands.txt"
"${compose[@]}" up -d --no-deps app-a app-b
for ((i=0;i<150;i++)); do
  count=$(psql_lab -Atc "SELECT count(*) FROM (SELECT username,state FROM app_a.registration_attempt UNION ALL SELECT username,state FROM app_b.registration_attempt) s WHERE username LIKE 'lab_review_%' AND state IN ('COMPENSATED','COMPLETED','REVIEW_REQUIRED')")
  test "$count" = 8 && break
  sleep 2
done
test "$count" = 8
psql_lab -At -F $'\t' > "$evidence/review-results.tsv" <<'SQL'
SELECT 'app_a',a.attempt_id,a.state,(SELECT count(*) FROM app_a.registration_review_event e WHERE e.attempt_id=a.attempt_id AND e.event_code IN ('confirm_enable','confirm_delete') AND actor='reglab') FROM app_a.registration_attempt a WHERE a.username LIKE 'lab_review_%'
UNION ALL
SELECT 'app_b',a.attempt_id,a.state,(SELECT count(*) FROM app_b.registration_review_event e WHERE e.attempt_id=a.attempt_id AND e.event_code IN ('confirm_enable','confirm_delete') AND actor='reglab') FROM app_b.registration_attempt a WHERE a.username LIKE 'lab_review_%';
SQL
verify verify-review | tee "$evidence/review.log"
snapshot_users > "$evidence/users-before-recovery.tsv"
for phase in pg kc; do
  "${compose[@]}" stop app-a app-b
  verify fixture "$phase" | psql_lab > "$evidence/seed-$phase.log"
  service=postgres
  if test "$phase" = kc; then service=keycloak; fi
  id=$("${compose[@]}" ps -q "$service")
  before=$(docker inspect --format '{{.State.StartedAt}}' "$id")
  "${compose[@]}" restart "$service"
  after=$(docker inspect --format '{{.State.StartedAt}}' "$id")
  test "$before" != "$after"
  printf 'service=%s\nbefore=%s\nafter=%s\n' "$service" "$before" "$after" > "$evidence/restart-$phase-service.txt"
  "${compose[@]}" up -d --wait postgres keycloak fault-proxy
  # Setup is idempotent; additionally verifies remote readiness after each restart.
  for attempt in {1..20}; do
    if verify setup 2>&1 | tee -a "$evidence/restart-$phase-readiness.log"; then break; fi
    test "$attempt" -lt 20 || exit 1
    sleep 3
  done
  replicas=1
  if test "$phase" = kc; then replicas=2; fi
  "${compose[@]}" up -d --no-deps --scale "app-a=$replicas" --scale "app-b=$replicas" app-a app-b
  for app in app-a app-b; do
    mapfile -t ids < <("${compose[@]}" ps -q "$app")
    test "${#ids[@]}" -eq "$replicas"
    docker inspect --format '{{.Name}} {{.State.Status}} {{.State.StartedAt}}' "${ids[@]}" >> "$evidence/restart-$phase-instances.txt"
    for id in "${ids[@]}"; do test "$(docker inspect -f '{{.State.Running}}' "$id")" = true; done
  done
  # No database tampering to accelerate the recovery: only initial overdue test rows.
  done_count=0
  for ((i=0;i<150;i++)); do
    done_count=$(psql_lab -Atc "SELECT count(*) FROM (SELECT username,state FROM app_a.registration_attempt UNION ALL SELECT username,state FROM app_b.registration_attempt) s WHERE username LIKE 'lab_restart_${phase}_%' AND state='COMPENSATED'")
    test "$done_count" = 24 && break
    sleep 2
  done
  test "$done_count" = 24
  psql_lab -At -F $'\t' -c "SELECT 'app-a',attempt_id,state,coalesce(keycloak_user_id,'') FROM app_a.registration_attempt WHERE username LIKE 'lab_restart_${phase}_%' UNION ALL SELECT 'app-b',attempt_id,state,coalesce(keycloak_user_id,'') FROM app_b.registration_attempt WHERE username LIKE 'lab_restart_${phase}_%'" > "$evidence/restart-$phase.tsv"
  verify verify-restart "$phase" | tee "$evidence/restart-$phase.log"
done
snapshot_users > "$evidence/users-after-recovery.tsv"
cmp "$evidence/users-before-recovery.tsv" "$evidence/users-after-recovery.tsv"
psql_lab -Atc 'SELECT version()' > "$evidence/postgres-version.txt"
"${compose[@]}" exec -T keycloak /opt/keycloak/bin/kc.sh --version > "$evidence/keycloak-version.txt"
grep -F "$version" "$evidence/keycloak-version.txt" >/dev/null
grep -F "PostgreSQL 16." "$evidence/postgres-version.txt" >/dev/null
echo "Isolated acceptance completed; final exit also depends on cleanup"
