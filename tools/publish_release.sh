#!/usr/bin/env bash
# Last step of the release workflow: commits the new version, sets the tag, publishes the files in dist/ and brings
# the commit back to main and release. Safe to run again if it stopped halfway.
#   tools/publish_release.sh VERSION      after tools/version.py prepare and tools/collect_release.sh, needs GH_TOKEN
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="$1"
TAG="v$VERSION"
git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"

# ---- commit and tag
if git rev-parse -q --verify "refs/tags/$TAG" >/dev/null; then
  git merge-base --is-ancestor HEAD "$TAG" || { echo "::error::The tag $TAG exists already and belongs to another commit."; exit 1; }
  echo "$TAG exists already, continuing with it."
  git checkout --quiet --force --detach "$TAG"
else
  git add app/build.gradle.kts CHANGELOG.md
  git diff --cached --quiet || git commit --quiet -m "Release $VERSION"
  git tag -a "$TAG" -m "Bloom $VERSION"
  git push --quiet origin "refs/tags/$TAG"
fi

# ---- GitHub release
DRAFT="$(gh release view "$TAG" --json isDraft --jq .isDraft 2>/dev/null || echo missing)"
if [ "$DRAFT" = false ]; then
  echo "The release $TAG is published already."
else
  [ "$DRAFT" = missing ] || gh release delete "$TAG" --yes    # left over from an interrupted upload
  NOTES="$(mktemp)"
  python3 tools/version.py notes "$VERSION" > "$NOTES"
  gh release create "$TAG" dist/* --verify-tag --title "Bloom $VERSION" --notes-file "$NOTES"
fi

# ---- back to the branches
# Brings $TAG into the checked-out branch: fast-forward if nothing was pushed in the meantime, otherwise a merge.
bring_back() {
  git merge --quiet --ff-only "$TAG" 2>/dev/null && return
  git merge --quiet --no-ff --no-commit "$TAG" >/dev/null 2>&1 || true    # conflicts are handled below
  # The changelog cannot be merged line by line: entries added since then must stay under "Unreleased".
  git checkout --quiet HEAD -- CHANGELOG.md
  if [ -n "$(git ls-files --unmerged app/build.gradle.kts)" ]; then git checkout --quiet HEAD -- app/build.gradle.kts; fi
  python3 "$VERSION_PY" adopt "$VERSION" || return 1
  git add CHANGELOG.md app/build.gradle.kts
  [ -z "$(git ls-files --unmerged)" ] && git commit --quiet -m "Merge $TAG into $BRANCH"
}
VERSION_PY="$PWD/tools/.version-$VERSION.py"    # this commit's copy, the branches may have another one
cp tools/version.py "$VERSION_PY"
trap 'rm -f "$VERSION_PY"' EXIT
for BRANCH in release main; do
  git fetch --quiet origin "$BRANCH"
  if git merge-base --is-ancestor "$TAG" FETCH_HEAD; then continue; fi
  git checkout --quiet --force --detach FETCH_HEAD
  if ! bring_back || ! git push --quiet origin "HEAD:refs/heads/$BRANCH"; then
    echo "::error::$TAG is published, but could not be merged into $BRANCH. Merge the tag into $BRANCH by hand."
    exit 1
  fi
done
