#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
runtime="${SSO_SLO_RUNTIME_DIR:-$(mktemp -d "${TMPDIR:-/tmp}/keycloak-sso-slo-lab.XXXXXXXX")}"
root="$runtime/registration-matrix-evidence/$(date -u +%Y%m%dT%H%M%SZ)-$$"
mkdir -p "$(dirname "$root")"
mkdir "$root"
printf 'version\texit_code\n' > "$root/results.tsv"
version=26.8.4
rc=0
REGISTRATION_EVIDENCE_DIR="$root/keycloak-$version" \
  bash scripts/test-registration-isolated.sh 2>&1 | tee "$root/keycloak-$version.console.log" || rc=$?
printf '%s\t%s\n' "$version" "$rc" >> "$root/results.tsv"
cat "$root/results.tsv"
echo "Evidence: $root"
exit "$rc"
