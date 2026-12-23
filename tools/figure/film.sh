#!/bin/sh
# Makes a looping picture (.webp) and a video (.mp4) from the frames animate.py wrote.
#   film.sh <dir with order.txt and the frames> <out, without ending> [background colour, white if left out]
# Both are cut to the space she needs over the whole movement. Needs ffmpeg and ImageMagick.
set -eu
dir="$1"; out="$2"; back="${3:-white}"
[ -f "$dir/order.txt" ] || { echo "film.sh: $dir/order.txt is missing: run animate.py first" >&2; exit 1; }
last=$(sed -n 's/^file //p' "$dir/order.txt" | sort -u | while read -r f; do [ -f "$dir/$f" ] || echo "$f"; done)
[ -z "$last" ] || { echo "film.sh: frames missing:" $last >&2; exit 1; }
size=$(magick identify -format '%w' "$dir/000.png")
box=$(magick "$dir"/[0-9]*.png -background none -layers flatten -bordercolor none -format '%@' info:)
crop=$(echo "$box" | awk -F'[x+]' -v s="$size" '{m = 24; x = $3 - m; y = $4 - m; if (x < 0) x = 0; if (y < 0) y = 0
    w = $1 + 2 * m; h = $2 + 2 * m; if (x + w > s) w = s - x; if (y + h > s) h = s - y; printf "%d:%d:%d:%d", int(w / 2) * 2, int(h / 2) * 2, x, y}')
fps=$(awk '/^duration/ {if (!m || $2 < m) m = $2} END {printf "%d", 1 / m + 0.5}' "$dir/order.txt")
filter="[0:v]fps=$fps,crop=$crop,format=rgba,split[a][b];[a]drawbox=c=$back:t=fill:replace=1[c];[c][b]overlay=format=auto"
ffmpeg -v error -y -f concat -safe 0 -i "$dir/order.txt" -filter_complex "$filter" -c:v libwebp_anim -quality 88 -loop 0 "$out.webp"
ffmpeg -v error -y -stream_loop 2 -f concat -safe 0 -i "$dir/order.txt" -filter_complex "$filter,format=yuv420p" -c:v libx264 -crf 16 -preset slow -movflags +faststart "$out.mp4"
echo "WROTE $out.webp $out.mp4"
