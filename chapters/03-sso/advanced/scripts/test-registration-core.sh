#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python3 scripts/check-registration-parity.py
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
if command -v javac >/dev/null; then
  compiler=(javac --release 21)
else
  compiler=(java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21)
  echo "Compiler module fallback: source/target 21, current runtime APIs (not --release)"
fi
for app in a b; do
  pkg="com/example/app${app}/service/registration"
  echo "=== App ${app^^} ==="
  "${compiler[@]}" -encoding UTF-8 -d "$out" \
    "backend/app-$app/src/main/java/$pkg/RegistrationCoordinator.java" \
    "backend/app-$app/src/test/java/$pkg/RegistrationFaultHarness.java"
  java -cp "$out" "com.example.app${app}.service.registration.RegistrationFaultHarness"
done
