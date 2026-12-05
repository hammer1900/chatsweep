#!/usr/bin/env bash
# Rebuild demo-media/ from Pexels. Marketing assets only; not shipped.
# Needs curl, ImageMagick (convert) and ffmpeg.
set -euo pipefail
cd "$(dirname "$0")/.."

for tool in curl convert ffmpeg; do
    command -v "$tool" >/dev/null || { echo "missing: $tool" >&2; exit 1; }
done

UA='Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36'
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

mkdir -p demo-media/photos demo-media/videos

photo() { # id name
    curl -sfL -A "$UA" \
        "https://images.pexels.com/photos/$1/pexels-photo-$1.jpeg?auto=compress&cs=tinysrgb&w=1600" \
        -o "$TMP/$2.orig"
    convert "$TMP/$2.orig" -auto-orient -strip -resize '1600x1600>' -quality 82 \
        "demo-media/photos/$2.jpg"
}

video() { # id name
    curl -sfL -A "$UA" "https://www.pexels.com/download/video/$1/" -o "$TMP/$2.mp4"
    ffmpeg -loglevel error -y -i "$TMP/$2.mp4" -t 6 \
        -vf "scale=720:1280:force_original_aspect_ratio=decrease,pad=720:1280:(ow-iw)/2:(oh-ih)/2" \
        -an -map_metadata -1 -c:v libx264 -crf 27 -preset veryfast -movflags +faststart \
        "demo-media/videos/$2.mp4"
}

photo 6314564 dinner-toast
photo 34958805 tokyo-night
photo 39061306 beach-sunset
photo 36127064 friends-sunset
photo 6554665 wine-dinner
photo 17014071 beach-group

video 6396005 confetti-toast
video 8688882 friends-dancing

echo "rebuilt demo-media/ — keep CREDITS.md in sync"
