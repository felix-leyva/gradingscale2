#!/usr/bin/env bash
# `node --test` can pass without testing anything: a file that defines no test counts as one passing test.
# Every test file holds one group, so fewer suites than files means a group did not run.
set -euo pipefail
cd "$(dirname "$0")"
report="$(mktemp)"
trap 'rm -f "$report"' EXIT
files=(./*.test.mjs)
node --test --test-reporter=tap "${files[@]}" | tee "$report"
suites="$(awk '/^# suites [0-9]+/ { n = $3 } END { print n + 0 }' "$report")"
if [ "$suites" -lt "${#files[@]}" ]; then
  echo "Only $suites of ${#files[@]} test groups ran" >&2
  exit 1
fi
