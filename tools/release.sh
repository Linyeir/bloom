#!/usr/bin/env bash
# Starts a Bloom release. GitHub Actions then builds the signed APK, sets the tag and publishes the release
# (.github/workflows/release.yml), where Obtainium picks it up.
#
#   tools/release.sh 0.2.0              set the version, close the changelog section, commit, push main and release
#   tools/release.sh 0.2.0 --dry-run    show what would happen, change nothing
#
# Needs: a clean working tree on main that is up to date with origin, and the signing secrets on GitHub
# (once: tools/setup_signing.sh).
# Release notes: the section "Unreleased" in CHANGELOG.md, or the commit subjects since the last release if it is empty.
# If a release run fails: fix it on main, then start it again with `git push origin main:release`.
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-}"
if ! [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || ! [[ "${2:-}" =~ ^(--dry-run)?$ ]]; then
  echo "Usage: tools/release.sh X.Y.Z [--dry-run]"; exit 1
fi

git fetch --quiet --tags origin
if [ "${2:-}" = "--dry-run" ]; then
  python3 tools/version.py bump "$VERSION" --dry-run
  echo; echo "Dry run, nothing changed."; exit 0
fi

[ "$(git rev-parse --abbrev-ref HEAD)" = "main" ] || { echo "Not on main."; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Uncommitted changes. Commit or stash them first."; exit 1; }
git merge-base --is-ancestor origin/main HEAD || { echo "origin/main has newer commits. Pull first."; exit 1; }

python3 tools/version.py bump "$VERSION"
git add app/build.gradle.kts CHANGELOG.md
git commit -q -m "Release $VERSION"
git push -q --atomic origin main main:release
echo
echo "Pushed. The release appears at $(git remote get-url origin | sed 's/\.git$//')/releases when the workflow is done."
