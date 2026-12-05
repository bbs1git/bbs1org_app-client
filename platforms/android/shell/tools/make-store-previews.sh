#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CHROME="${CHROME_BIN:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
OUT="${1:-/tmp}"

if [ ! -x "$CHROME" ]; then
    echo "找不到 Chrome: $CHROME" >&2
    exit 1
fi

"$CHROME" \
    --headless=new \
    --disable-gpu \
    --hide-scrollbars \
    --force-device-scale-factor=2 \
    --window-size=1200,800 \
    --screenshot="$OUT/apk_notify_preview_api.png" \
    "file://$ROOT/tools/store-preview-api.html"

"$CHROME" \
    --headless=new \
    --disable-gpu \
    --hide-scrollbars \
    --force-device-scale-factor=2 \
    --window-size=1200,800 \
    --screenshot="$OUT/apk_notify_preview_notify.png" \
    "file://$ROOT/tools/store-preview-notify.html"

echo "$OUT/apk_notify_preview_api.png"
echo "$OUT/apk_notify_preview_notify.png"
