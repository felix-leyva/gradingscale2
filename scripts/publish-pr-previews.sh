#!/usr/bin/env bash
set -euo pipefail

DRY_RUN=false
if [[ "${1:-}" == "--dry-run" ]]; then
    DRY_RUN=true
    shift
fi

if [[ $# -ne 2 ]]; then
    echo "Usage: $0 [--dry-run] <slug> <png-dir>" >&2
    exit 1
fi

SLUG="$1"
PNG_DIR="$2"

if [[ -z "${SLUG}" || ! "${SLUG}" =~ ^[A-Za-z0-9._-]+$ || "${SLUG}" == *".."* ]]; then
    echo "Error: invalid slug '${SLUG}' (use letters, digits, '.', '_', or '-')." >&2
    exit 1
fi

if [[ ! -d "${PNG_DIR}" ]]; then
    echo "Error: PNG directory does not exist: ${PNG_DIR}" >&2
    exit 1
fi

shopt -s nullglob
PNG_FILES=("${PNG_DIR}"/*.png)
shopt -u nullglob
if [[ ${#PNG_FILES[@]} -eq 0 ]]; then
    echo "Error: no *.png files found in ${PNG_DIR}" >&2
    exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
ORIGIN_URL="$(git -C "${REPO_ROOT}" remote get-url origin)"

REPO_PATH=""
if [[ "${ORIGIN_URL}" =~ ^https://github\.com/([^/]+/[^/]+)/?$ ]]; then
    REPO_PATH="${BASH_REMATCH[1]}"
elif [[ "${ORIGIN_URL}" =~ ^git@github\.com:([^/]+/[^/]+)$ ]]; then
    REPO_PATH="${BASH_REMATCH[1]}"
elif [[ "${ORIGIN_URL}" =~ ^ssh://git@github\.com/([^/]+/[^/]+)/?$ ]]; then
    REPO_PATH="${BASH_REMATCH[1]}"
else
    echo "Error: could not parse GitHub <owner>/<repo> from origin URL: ${ORIGIN_URL}" >&2
    exit 1
fi
REPO_PATH="${REPO_PATH%/}"
REPO_PATH="${REPO_PATH%.git}"

AUTHOR_NAME="$(git -C "${REPO_ROOT}" config user.name || true)"
AUTHOR_EMAIL="$(git -C "${REPO_ROOT}" config user.email || true)"
AUTHOR_NAME="${AUTHOR_NAME:-Preview Bot}"
AUTHOR_EMAIL="${AUTHOR_EMAIL:-preview-bot@users.noreply.github.com}"

BRANCH="pr-previews/${SLUG}"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "${TMP_DIR}"' EXIT

TARGET_DIR="${TMP_DIR}/previews/${SLUG}"
mkdir -p "${TARGET_DIR}"
for file in "${PNG_FILES[@]}"; do
    cp "${file}" "${TARGET_DIR}/"
done

git -C "${TMP_DIR}" init -q -b "${BRANCH}"
git -C "${TMP_DIR}" config user.name "${AUTHOR_NAME}"
git -C "${TMP_DIR}" config user.email "${AUTHOR_EMAIL}"
git -C "${TMP_DIR}" add "previews/${SLUG}"
git -C "${TMP_DIR}" commit -q -m "chore(previews): publish screenshots for ${SLUG}"
COMMIT_SHA="$(git -C "${TMP_DIR}" rev-parse HEAD)"

if [[ "${DRY_RUN}" == "true" ]]; then
    echo "Dry run complete (not pushed)."
else
    git -C "${TMP_DIR}" remote add origin "${ORIGIN_URL}"
    git -C "${TMP_DIR}" push --force origin "${BRANCH}"
    echo "Published to branch ${BRANCH}."
fi

echo "Branch: ${BRANCH}"
echo "Commit: ${COMMIT_SHA}"
echo ""
echo "Markdown image tags:"
for file in "${PNG_FILES[@]}"; do
    filename="$(basename "${file}")"
    alt_text="${filename%.png}"
    echo "<img src=\"https://raw.githubusercontent.com/${REPO_PATH}/${COMMIT_SHA}/previews/${SLUG}/${filename}\" alt=\"${alt_text}\" />"
done
