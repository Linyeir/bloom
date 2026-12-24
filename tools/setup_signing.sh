#!/usr/bin/env bash
# One-time setup of the release signing. Creates Bloom's signing key and stores it as secrets of the GitHub
# repository, where the release workflow uses it.
#
#   tools/setup_signing.sh              create the key if there is none, then upload the secrets
#   tools/setup_signing.sh --no-upload  only create the key
#
# The key stays in ~/.config/bloom (or $BLOOM_SIGNING_DIR). BACK THAT FOLDER UP: updates only install when they
# are signed with the same key, and GitHub never shows a secret again.
# Needs: keytool (from tools/setup_android.sh), openssl, and the GitHub CLI `gh`, logged in.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f tools/android-env.sh ] && source tools/android-env.sh
UPLOAD=1
case "${1:-}" in "") ;; --no-upload) UPLOAD=0 ;; *) sed -n '2,11s/^# \{0,1\}//p' "$0"; exit 1 ;; esac
DIR="${BLOOM_SIGNING_DIR:-$HOME/.config/bloom}"
KEY="$DIR/bloom-release.jks"
PROPS="$DIR/keystore.properties"
umask 077
mkdir -p "$DIR"

if [ -f "$KEY" ] && [ -f "$PROPS" ]; then
  echo "Using the existing key $KEY"
elif [ -e "$KEY" ] || [ -e "$PROPS" ]; then
  echo "Only one of $KEY and $PROPS exists. Restore the other one from your backup."; exit 1
else
  PASSWORD="$(openssl rand -hex 24)"
  export PASSWORD
  keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -storepass:env PASSWORD -alias bloom \
    -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Bloom"
  printf 'storeFile=%s\nstorePassword=%s\nkeyAlias=bloom\nkeyPassword=%s\n' "$KEY" "$PASSWORD" "$PASSWORD" > "$PROPS"
  echo "Created $KEY"
fi
if [ ! -e keystore.properties ]; then
  cp "$PROPS" keystore.properties    # for tools/build_apk.sh --release on this PC, ignored by git
fi

if [ "$UPLOAD" = 1 ]; then
  REPO="$(git remote get-url origin | sed -nE 's#^(https://([^/@]+@)?github\.com/|git@github\.com:|ssh://git@github\.com/)([^/]+/[^/]+)$#\3#p' | sed 's/\.git$//')"
  [ -n "$REPO" ] || { echo "origin is not a GitHub repository."; exit 1; }
  base64 -w0 "$KEY" | gh secret set KEYSTORE_BASE64 --repo "$REPO"
  sed -n 's/^storePassword=//p' "$PROPS" | tr -d '\n' | gh secret set KEYSTORE_PASSWORD --repo "$REPO"
  echo "The secrets are set in $REPO."
fi
echo
echo "Now back up $DIR, for example in your password manager. Without this key there are no more updates."
