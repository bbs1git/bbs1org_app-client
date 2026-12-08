#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/homebrew/share/android-commandlinetools}}"
BUILD_TOOLS="${BUILD_TOOLS:-$SDK/build-tools/35.0.0}"
PLATFORM="${ANDROID_PLATFORM:-$SDK/platforms/android-35/android.jar}"
APP_VERSION="1.4.0"
VERSION_CODE="16"
MIN_SDK="23"
TARGET_SDK="34"

AAPT2="$BUILD_TOOLS/aapt2"
D8="$BUILD_TOOLS/d8"
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER="$BUILD_TOOLS/apksigner"

for tool in "$AAPT2" "$D8" "$ZIPALIGN" "$APKSIGNER" "$PLATFORM"; do
    if [ ! -e "$tool" ]; then
        echo "缺少 Android 构建工具: $tool" >&2
        exit 1
    fi
done

if [ ! -x "$AAPT2" ]; then
    chmod +x "$AAPT2"
fi

BUILD="$ROOT/build"
DIST="$ROOT/dist"
KS_DIR="$ROOT/keystore"
KEYSTORE="$KS_DIR/bbs1-release.jks"
KEY_ALIAS="bbs1"
KEY_PASS="${BBS1_KEYSTORE_PASSWORD:-}"
KEY_PASS_FILE="$KS_DIR/password.txt"

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$DIST" "$KS_DIR"

if [ -z "$KEY_PASS" ]; then
    if [ -f "$KEY_PASS_FILE" ]; then
        KEY_PASS="$(cat "$KEY_PASS_FILE")"
    else
        if command -v openssl >/dev/null 2>&1; then
            KEY_PASS="$(openssl rand -hex 16)"
        else
            KEY_PASS="bbs1-$(date +%s)-${RANDOM}"
        fi
        printf '%s' "$KEY_PASS" > "$KEY_PASS_FILE"
        chmod 600 "$KEY_PASS_FILE"
    fi
fi

echo "==> 生成应用图标"
java -Djava.awt.headless=true "$ROOT/tools/IconGenerator.java" "$ROOT/res"

echo "==> 准备客户端红包签名配置"
python3 - "$ROOT" "$BUILD/gen" <<'PY'
import os, re, sys
from pathlib import Path
shell = Path(sys.argv[1])
plugin_file = shell.parents[3] / 'app/plugins/client_redpacket/plugin.php'
match = re.search(r"^const CLIENT_REDPACKET_SIGNING_KEY = '([a-f0-9]{64})';$", plugin_file.read_text(), re.MULTILINE)
if not match:
    raise SystemExit('客户端红包插件签名配置格式无效')
output = Path(sys.argv[2]) / 'org/bbs1/app/RedpacketSecret.java'
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text('package org.bbs1.app;\nfinal class RedpacketSecret { static final String KEY = "' + match[1] + '"; }\n')
os.chmod(output, 0o600)
PY

echo "==> 编译资源"
"$AAPT2" compile --dir "$ROOT/res" -o "$BUILD/res.zip"
"$AAPT2" link \
    -o "$BUILD/unsigned.apk" \
    -I "$PLATFORM" \
    --manifest "$ROOT/AndroidManifest.xml" \
    --java "$BUILD/gen" \
    --version-code "$VERSION_CODE" \
    --version-name "$APP_VERSION" \
    --min-sdk-version "$MIN_SDK" \
    --target-sdk-version "$TARGET_SDK" \
    "$BUILD/res.zip"

echo "==> 编译 Java"
find "$ROOT/java" "$BUILD/gen" -name '*.java' -print > "$BUILD/sources.txt"
javac \
    -encoding UTF-8 \
    -source 8 \
    -target 8 \
    -classpath "$PLATFORM" \
    -d "$BUILD/classes" \
    @"$BUILD/sources.txt"

echo "==> 生成 classes.dex"
find "$BUILD/classes" -name '*.class' -print > "$BUILD/classes.list"
"$D8" \
    --lib "$PLATFORM" \
    --min-api "$MIN_SDK" \
    --output "$BUILD/dex" \
    $(cat "$BUILD/classes.list")

(cd "$BUILD" && zip -q -j unsigned.apk dex/classes.dex)

echo "==> 对齐与签名"
"$ZIPALIGN" -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
    echo "==> 首次构建，生成签名证书"
    keytool -genkeypair \
        -keystore "$KEYSTORE" \
        -alias "$KEY_ALIAS" \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass "$KEY_PASS" \
        -keypass "$KEY_PASS" \
        -dname "CN=bbs1.org, OU=bbs1, O=bbs1, L=Shanghai, ST=Shanghai, C=CN"
fi

OUTPUT="$DIST/bbs1-${APP_VERSION}.apk"
"$APKSIGNER" sign \
    --ks "$KEYSTORE" \
    --ks-key-alias "$KEY_ALIAS" \
    --ks-pass "pass:$KEY_PASS" \
    --key-pass "pass:$KEY_PASS" \
    --out "$OUTPUT" \
    "$BUILD/aligned.apk"

"$APKSIGNER" verify --verbose "$OUTPUT"
echo
echo "APK: $OUTPUT"
echo "大小: $(du -h "$OUTPUT" | awk '{print $1}')"
echo "版本: $APP_VERSION ($VERSION_CODE)"
