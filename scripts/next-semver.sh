#!/usr/bin/env bash
set -euo pipefail

# Computes the next SemVer (MAJOR.MINOR.PATCH) based on git commits since the latest v*.*.* tag.
# Rules (Conventional Commits):
#   - MAJOR: commit message contains "BREAKING CHANGE" or "<type>!:"
#   - MINOR: commit subject starts with "feat:" or "feat("
#   - PATCH: everything else (fixes, chores, refactors, etc.)

LATEST_TAG=$(git tag --list 'v[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | head -n 1 || true)

if [[ -z "${LATEST_TAG}" ]]; then
  MAJOR=0
  MINOR=0
  PATCH=0
  RANGE="HEAD"
else
  VERSION="${LATEST_TAG#v}"
  IFS='.' read -r MAJOR MINOR PATCH <<< "${VERSION}"
  RANGE="${LATEST_TAG}..HEAD"
fi

COMMITS=$(git log "${RANGE}" --pretty=format:"%s%n%b" 2>/dev/null || true)

if [[ -z "${COMMITS}" ]]; then
  echo "${MAJOR}.${MINOR}.${PATCH}"
  exit 0
fi

if echo "${COMMITS}" | grep -Eq '(^BREAKING CHANGE:|^[a-z]+(\([^)]+\))?!:)'; then
  MAJOR=$((MAJOR + 1))
  MINOR=0
  PATCH=0
elif echo "${COMMITS}" | grep -Eq '^feat(\([^)]+\))?:'; then
  MINOR=$((MINOR + 1))
  PATCH=0
else
  PATCH=$((PATCH + 1))
fi

echo "${MAJOR}.${MINOR}.${PATCH}"
