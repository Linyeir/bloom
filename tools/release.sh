#!/usr/bin/env bash
# Publishes a Bloom release on the Forgejo instance, where Obtainium picks it up.
#
#   tools/release.sh 0.2.0              bump the version, build the signed APK, tag, push, upload
#   tools/release.sh 0.2.0 --dry-run    show what would happen, change nothing
#
# Needs: a clean working tree on main, keystore.properties (see HANDOVER.md), and a Forgejo token with
# repository read and write access in ~/.config/bloom/forgejo-token (or in $FORGEJO_TOKEN).
# Release notes: content of release-notes.md if it exists (then emptied for the next release),
# otherwise the commit subjects since the last tag.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

VERSION="${1:-}"
DRY=0
[ "${2:-}" = "--dry-run" ] && DRY=1
if ! [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "Usage: tools/release.sh X.Y.Z [--dry-run]"; exit 1
fi
TAG="v$VERSION"
GRADLE=app/build.gradle.kts

# ---- checks
[ "$(git rev-parse --abbrev-ref HEAD)" = "main" ] || { echo "Not on main."; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Uncommitted changes. Commit or stash them first."; exit 1; }
git rev-parse -q --verify "refs/tags/$TAG" >/dev/null && { echo "Tag $TAG exists already."; exit 1; }
[ -f keystore.properties ] || { echo "keystore.properties is missing (see HANDOVER.md, release prep)."; exit 1; }
TOKEN="${FORGEJO_TOKEN:-$(cat ~/.config/bloom/forgejo-token 2>/dev/null || true)}"
[ -n "$TOKEN" ] || { echo "No Forgejo token in \$FORGEJO_TOKEN or ~/.config/bloom/forgejo-token."; exit 1; }

# The forge, owner and repository come from the origin remote, e.g. https://forge.linyeir.net/lukasdohn/Bloom.git
REMOTE="$(git remote get-url origin)"
read -r FORGE OWNER REPO < <(python3 - "$REMOTE" <<'PY'
import re, sys
url = sys.argv[1]
m = re.match(r'^(?:https?://([^/]+)/|git@([^:]+):|ssh://git@([^/:]+)(?::\d+)?/)([^/]+)/([^/]+?)(?:\.git)?/?$', url)
if not m:
    sys.exit(f"Cannot read the forge from the remote {url}")
host = m.group(1) or m.group(2) or m.group(3)
print(f"https://{host}", m.group(4), m.group(5))
PY
)
FORGE="${FORGEJO_URL:-$FORGE}"
API="$FORGE/api/v1/repos/$OWNER/$REPO"

OLD_CODE="$(sed -n 's/^ *versionCode = \([0-9]*\).*/\1/p' "$GRADLE")"
NEW_CODE=$((OLD_CODE + 1))
LAST_TAG="$(git describe --tags --abbrev=0 2>/dev/null || true)"
if [ -s release-notes.md ]; then
  NOTES="$(cat release-notes.md)"
else
  NOTES="$(git log --pretty='- %s' ${LAST_TAG:+"$LAST_TAG"..HEAD})"
fi

echo "Release $TAG (versionCode $OLD_CODE → $NEW_CODE) to $API"
echo "--- notes"; echo "$NOTES"; echo "---"
[ "$DRY" = 1 ] && { echo "Dry run, nothing changed."; exit 0; }

# ---- version, build, tag
sed -i "s/^\( *versionCode = \)[0-9]*/\1$NEW_CODE/; s/^\( *versionName = \)\"[^\"]*\"/\1\"$VERSION\"/" "$GRADLE"
tools/build_apk.sh --release
mkdir -p dist
APK="dist/bloom-$TAG.apk"
cp app/build/outputs/apk/release/app-release.apk "$APK"
[ -s release-notes.md ] && : > release-notes.md
git add "$GRADLE" $( [ -f release-notes.md ] && echo release-notes.md )
git commit -q -m "Release $TAG"
git tag -a "$TAG" -m "Bloom $VERSION"
git push -q origin main "$TAG"

# ---- Forgejo release and APK
BODY="$(python3 -c 'import json, sys; print(json.dumps({"tag_name": sys.argv[1], "name": "Bloom " + sys.argv[2], "body": sys.argv[3], "draft": False, "prerelease": False}))' "$TAG" "$VERSION" "$NOTES")"
RESPONSE="$(curl -fsS -X POST "$API/releases" -H "Authorization: token $TOKEN" -H "Content-Type: application/json" -d "$BODY")"
RELEASE_ID="$(printf '%s' "$RESPONSE" | python3 -c 'import json, sys; print(json.load(sys.stdin)["id"])')"
curl -fsS -X POST "$API/releases/$RELEASE_ID/assets?name=$(basename "$APK")" \
  -H "Authorization: token $TOKEN" -F "attachment=@$APK;type=application/vnd.android.package-archive" >/dev/null
echo "Published $TAG: $FORGE/$OWNER/$REPO/releases/tag/$TAG"
