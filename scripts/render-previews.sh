#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 || $# -gt 3 ]]; then
    echo "Usage: $0 <gradle-module> <test-filter> [output-dir]" >&2
    exit 1
fi

MODULE="$1"
TEST_FILTER="$2"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
OUTPUT_DIR="${3:-${REPO_ROOT}/build/pr-previews}"

mkdir -p "${OUTPUT_DIR}"
OUTPUT_DIR="$(cd "${OUTPUT_DIR}" && pwd)"

export SENTRY_DSN="${SENTRY_DSN:-https://dummy@example.invalid/0}"
export SENTRY_ORG="${SENTRY_ORG:-dummy}"
export SENTRY_PROJECT_NAME="${SENTRY_PROJECT_NAME:-dummy}"
export SENTRY_AUTH_TOKEN="${SENTRY_AUTH_TOKEN:-dummy}"
export PREVIEW_OUTPUT_DIR="${OUTPUT_DIR}"

GRADLE_ARGS=()
if [[ -n "${GRADLE_INIT_SCRIPT:-}" ]]; then
    GRADLE_ARGS+=(--init-script "${GRADLE_INIT_SCRIPT}")
fi

"${REPO_ROOT}/gradlew" \
    "${GRADLE_ARGS[@]}" \
    "${MODULE}:jvmTest" \
    --tests "${TEST_FILTER}" \
    --rerun-tasks

echo ""
echo "Generated PNG previews under ${OUTPUT_DIR}:"
FOUND=0
while IFS= read -r png_file; do
    FOUND=1
    size_bytes="$(wc -c < "${png_file}" | tr -d ' ')"
    echo "  ${png_file} (${size_bytes} bytes)"
done < <(find "${OUTPUT_DIR}" -type f -name '*.png' | sort)

if [[ "${FOUND}" -eq 0 ]]; then
    echo "  (none found)" >&2
    exit 1
fi
