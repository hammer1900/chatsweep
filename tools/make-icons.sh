#!/usr/bin/env bash
# Regenerate launcher icons from docs/brand/icon-source.svg.
# Needs inkscape and ImageMagick (convert).
set -euo pipefail
cd "$(dirname "$0")/.."

for tool in inkscape convert; do
    command -v "$tool" >/dev/null || { echo "missing: $tool" >&2; exit 1; }
done

SRC=docs/brand/icon-source.svg
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

inkscape "$SRC" --export-type=png --export-filename="$TMP/art.png" \
    --export-width=2048 --export-height=2048 >/dev/null 2>&1

# Trim, then fit the glyph to 59% of a 1024 canvas: inside the adaptive safe zone.
convert "$TMP/art.png" -trim +repage -resize 600x600 "$TMP/art_mint.png"
convert "$TMP/art_mint.png" -alpha extract "$TMP/mask.png"
convert -size 600x600 xc:'#0F1113' "$TMP/mask.png" -alpha off \
    -compose CopyOpacity -composite "$TMP/art_dark.png"
convert -size 600x600 xc:white "$TMP/mask.png" -alpha off \
    -compose CopyOpacity -composite "$TMP/art_white.png"

convert -size 1024x1024 xc:none "$TMP/art_dark.png" -gravity center -composite "$TMP/fg.png"
convert -size 1024x1024 xc:none "$TMP/art_white.png" -gravity center -composite "$TMP/mono.png"
convert -size 1024x1024 xc:'#9BE3B8' "$TMP/art_dark.png" -gravity center -composite "$TMP/legacy.png"
convert -size 1024x1024 xc:none -fill '#9BE3B8' -draw "circle 512,512 512,0" "$TMP/circle.png"
convert "$TMP/circle.png" "$TMP/art_dark.png" -gravity center -composite "$TMP/round.png"

R=app/src/main/res
set -- mdpi 48 108 hdpi 72 162 xhdpi 96 216 xxhdpi 144 324 xxxhdpi 192 432
while [ $# -gt 0 ]; do
    d=$1; leg=$2; fg=$3; shift 3
    convert "$TMP/fg.png" -resize "${fg}x${fg}!" "$R/mipmap-$d/ic_launcher_foreground.png"
    convert "$TMP/mono.png" -resize "${fg}x${fg}!" "$R/mipmap-$d/ic_launcher_monochrome.png"
    convert "$TMP/legacy.png" -resize "${leg}x${leg}!" -alpha off "$R/mipmap-$d/ic_launcher.png"
    convert "$TMP/round.png" -resize "${leg}x${leg}!" "$R/mipmap-$d/ic_launcher_round.png"
done

convert "$TMP/legacy.png" -resize 512x512! -alpha off \
    fastlane/metadata/android/en-US/images/icon.png

echo "icons regenerated"
