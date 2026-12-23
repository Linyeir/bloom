#!/bin/sh
# The only way renders of the figure are looked at or shown: always next to what they are measured against.
#
#   compare.sh [--blind] <out.png> <pose> <label>=<render.png> [<label>=<render.png> ...]
#       The reference pictures of <pose> first, then the renders, all at one height. Fails when the pose
#       has no reference pictures, on purpose. --blind names the renders A, B, C in shuffled order and
#       writes which is which to <out>.key.txt, for a reviewer who must not know.
#   compare.sh --baseline <out.png> <dir with stand.png forward_fold.png plank.png downward_dog.png>
#       The four accepted poses as Linyeir accepted them (design/figure/accepted) above the same poses now.
#
# References are third-party pictures, look only: they live in sources/figure-refs/<pose>/ (git-ignored;
# another place with BLOOM_FIGURE_REFS) and the sheets must be written to a git-ignored place too.
set -eu
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
REFS="${BLOOM_FIGURE_REFS:-$ROOT/sources/figure-refs}"
ACCEPTED="$ROOT/design/figure/accepted" # the stills Linyeir accepted last (round 22, 23 December)
H=760
FONT="$(fc-match -f '%{file}' 'DejaVu Sans:bold' 2>/dev/null || true)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
label() { magick "$1" +repage -background white -gravity north -splice 0x44 ${FONT:+-font "$FONT"} -pointsize 24 -fill black -annotate +0+8 "$2" "$3"; }

if [ "${1:-}" = "--baseline" ]; then
    out="$2"; now="$3"
    n=0
    for tile in stand forward_fold plank downward_dog; do
        set -- $tile; n=$((n + 1))
        [ -f "$now/$1.png" ] || { echo "compare.sh: $now/$1.png is missing: render all four accepted poses" >&2; exit 1; }
        magick "$ACCEPTED/$1.png" -resize 500x500 "$TMP/a$n.png"
        magick "$now/$1.png" -resize 500x500 "$TMP/b$n.png"
    done
    magick "$TMP"/a?.png +append "$TMP/a.png"; magick "$TMP"/b?.png +append "$TMP/b.png"
    label "$TMP/a.png" "Accepted (round 22): stand, forward fold, plank, downward dog" "$TMP/la.png"
    label "$TMP/b.png" "Now" "$TMP/lb.png"
    magick "$TMP/la.png" "$TMP/lb.png" -append "$out"
    echo "WROTE $out"; exit 0
fi

blind=0; [ "${1:-}" = "--blind" ] && { blind=1; shift; }
[ $# -ge 3 ] || { sed -n '2,12p' "$0" >&2; exit 2; }
out="$1"; pose="$2"; shift 2
found=0
for r in "$REFS/$pose"/*; do
    [ -f "$r" ] || continue
    found=$((found + 1)); name="$(basename "${r%.*}" | sed 's/^[0-9]*-//')"
    magick "$r" -resize "x$H" "$TMP/r.png"; label "$TMP/r.png" "Reference: $name" "$TMP/0ref$found.png"
done
[ "$found" -gt 0 ] || { echo "compare.sh: no reference pictures in $REFS/$pose. Renders are not judged without them: ask Linyeir for references of this pose." >&2; exit 1; }
if [ "$blind" = 1 ]; then printf '%s\n' "$@" | shuf > "$TMP/order"; else printf '%s\n' "$@" > "$TMP/order"; fi
n=0; : > "$TMP/key"
while IFS= read -r item; do
    n=$((n + 1)); name="${item%%=*}"; file="${item#*=}"
    [ -f "$file" ] || { echo "compare.sh: $file not found" >&2; exit 1; }
    if [ "$blind" = 1 ]; then letter="$(printf "\\$(printf '%03o' $((64 + n)))")"; echo "$letter = $name ($file)" >> "$TMP/key"; name="Render $letter"; fi
    magick "$file" -trim +repage -resize "x$((H - 60))" -background white -gravity south -extent "x$H" -bordercolor white -border 30x0 "$TMP/t.png"
    label "$TMP/t.png" "$name" "$TMP/1r$(printf '%02d' $n).png"
done < "$TMP/order"
magick "$TMP"/0ref*.png "$TMP"/1r*.png +append "$out"
[ "$blind" = 1 ] && cp "$TMP/key" "${out%.png}.key.txt"
echo "WROTE $out"
