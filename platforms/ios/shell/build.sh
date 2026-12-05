#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

if ! xcodebuild -version >/dev/null 2>&1; then
    echo "需要安装完整 Xcode，并在 Xcode > Settings > Locations 里选择 Command Line Tools。" >&2
    exit 1
fi

python3 tools/generate_project.py >/dev/null

SIGN_ARGS=(CODE_SIGNING_ALLOWED=NO)
if [ -n "${DEVELOPMENT_TEAM:-}" ]; then
    SIGN_ARGS=(
        CODE_SIGN_STYLE=Automatic
        DEVELOPMENT_TEAM="$DEVELOPMENT_TEAM"
        -allowProvisioningUpdates
    )
fi

xcodebuild \
    -project BBS1.xcodeproj \
    -scheme BBS1 \
    -configuration Release \
    -sdk iphoneos \
    -derivedDataPath "$ROOT/build" \
    "${SIGN_ARGS[@]}" \
    build

APP="$ROOT/build/Build/Products/Release-iphoneos/BBS1.app"
mkdir -p "$ROOT/dist"
rm -f "$ROOT/dist/bbs1-ios-1.0.0-unsigned.ipa"
(
    cd "$(dirname "$APP")"
    mkdir -p "$ROOT/build/Payload"
    rm -rf "$ROOT/build/Payload/BBS1.app"
    cp -R "$APP" "$ROOT/build/Payload/BBS1.app"
    zip -qry "$ROOT/dist/bbs1-ios-1.0.0-unsigned.ipa" Payload
)

echo "APP: $APP"
echo "IPA: $ROOT/dist/bbs1-ios-1.0.0-unsigned.ipa"
