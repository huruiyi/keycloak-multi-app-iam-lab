#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD/registration-matrix-evidence/$(date -u +%Y%m%dT%H%M%SZ)-$$"
mkdir -p "$(dirname "$root")"
mkdir "$root"
printf 'version\texit_code\n' > "$root/results.tsv"
overall=0
for version in 23.0.0 26.5.2; do
  rc=0
  KEYCLOAK_LAB_VERSION="$version" REGISTRATION_EVIDENCE_DIR="$root/keycloak-$version" \
    bash scripts/test-registration-isolated.sh 2>&1 | tee "$root/keycloak-$version.console.log" || rc=$?
  printf '%s\t%s\n' "$version" "$rc" >> "$root/results.tsv"
  if test "$rc" != 0; then overall=1; fi
done
cat "$root/results.tsv"
echo "Evidence: $root"
exit "$overall"
