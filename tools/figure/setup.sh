#!/bin/sh
# One-time setup for the figure pipeline: installs the MPFB add-on (MakeHuman for Blender, GPL-3.0, its
# characters are CC0) into the pipeline's own Blender profile. Needs Blender 4.2 or newer and curl.
set -eu
HERE="$(cd "$(dirname "$0")" && pwd)"
HOME_DIR="${BLOOM_FIGURE_HOME:-$HOME/.cache/bloom-figure}"
URL="https://extensions.blender.org/download/sha256:c075b3e9b94b8e5556a5f03f4653602d02ea306de08126e8f55ed6dee28a2dad/add-on-mpfb-v2.0.18.zip"
SUM="c075b3e9b94b8e5556a5f03f4653602d02ea306de08126e8f55ed6dee28a2dad"
mkdir -p "$HOME_DIR"
[ -f "$HOME_DIR/mpfb.zip" ] || curl -sS -L -o "$HOME_DIR/mpfb.zip" "$URL"
echo "$SUM  $HOME_DIR/mpfb.zip" | sha256sum -c -
"$HERE/blender.sh" --command extension install-file -r user_default --enable "$HOME_DIR/mpfb.zip"
