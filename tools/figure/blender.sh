#!/bin/sh
# Runs Blender headless for the figure pipeline, with its own profile so your Blender settings stay untouched.
# PATH is cut down on purpose: a Homebrew python on PATH otherwise replaces Blender's own Python (no numpy).
#   tools/figure/blender.sh --python tools/figure/style_check.py -- out.png
HOME_DIR="${BLOOM_FIGURE_HOME:-$HOME/.cache/bloom-figure}"
mkdir -p "$HOME_DIR"
exec env PATH=/usr/bin:/bin BLENDER_USER_RESOURCES="$HOME_DIR" blender --background "$@"
