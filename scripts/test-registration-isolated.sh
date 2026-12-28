#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
project="registration-lab-$(date +%s)-$$"
compose=(docker compose -p "$project" -f infrastructure/registration-lab/compose.yml)
# Fresh local evidence directory; refuse to overwrite any previous evidence.
test ! -e registration-lab-evidence || { echo "Move existing registration-lab-evidence first"; exit 2; }
mkdir registration-lab-evidence
echo "Isolated project: $project"
cleanup() {
  rc=$?
  trap - EXIT
  "${compose[@]}" logs --no-color postgres keycloak app-a app-b fault-proxy > registration-lab-evidence/services.log 2>&1 || true
  "${compose[@]}" down -v --remove-orphans || { echo "Cleanup failed for $project"; rc=1; }
  exit "$rc"
}
trap cleanup EXIT
# No existing containers/volumes, host ports, external networks, or production configuration.
"${compose[@]}" up -d --wait postgres keycloak fault-proxy
"${compose[@]}" run --rm --no-deps verifier python /lab/verify.py setup | tee registration-lab-evidence/profile.log
"${compose[@]}" run --rm --no-deps tests | tee registration-lab-evidence/maven.log
test -s app-a/target/app-a-1.0.0.jar
test -s app-b/target/app-b-1.0.0.jar
"${compose[@]}" up -d --no-deps app-a app-b
"${compose[@]}" run --rm --no-deps verifier python /lab/verify.py race | tee registration-lab-evidence/race.log
# Dump only synthetic test rows. No password hash, private ownership token or admin token in evidence.
"${compose[@]}" exec -T postgres psql -X -v ON_ERROR_STOP=1 -U reglab -d registration_lab -A -t -F $'\t' > registration-lab-evidence/db-users.tsv <<'SQL'
SELECT 'app-a', username, email, keycloak_user_id, password LIKE '$2%' FROM app_a.users
UNION ALL
SELECT 'app-b', username, email, keycloak_user_id, password LIKE '$2%' FROM app_b.users;
SQL
"${compose[@]}" exec -T postgres psql -X -v ON_ERROR_STOP=1 -U reglab -d registration_lab -A -t -F $'\t' > registration-lab-evidence/db-journal.tsv <<'SQL'
SELECT 'app-a', username, email, state, coalesce(keycloak_user_id,'') FROM app_a.registration_attempt
UNION ALL
SELECT 'app-b', username, email, state, coalesce(keycloak_user_id,'') FROM app_b.registration_attempt;
SQL
"${compose[@]}" run --rm --no-deps verifier python /lab/verify.py verify-db | tee registration-lab-evidence/db-verification.log
echo "Isolated acceptance completed"
