#!/usr/bin/env bash
# `node --test` can pass without testing anything: a file that defines no test counts as one passing test.
# Every test file holds one group, so fewer suites than files means a group did not run.
set -euo pipefail
# The folder of the test files; the review script has its own (review/test).
cd "${1:-$(dirname "$0")}"
report="$(mktemp)"
trap 'rm -f "$report"' EXIT
files=(./*.test.mjs)
# One file at a time: every group creates its own namespace, and the emulator can spin for ever when
# several namespaces are created at once.
node --test --test-concurrency=1 --test-reporter=tap "${files[@]}" | tee "$report"
suites="$(awk '/^# suites [0-9]+/ { n = $3 } END { print n + 0 }' "$report")"
if [ "$suites" -lt "${#files[@]}" ]; then
  echo "Only $suites of ${#files[@]} test groups ran" >&2
  exit 1
fi
