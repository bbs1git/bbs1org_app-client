#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

BUBBLEWRAP_BIN="${BUBBLEWRAP_BIN:-bubblewrap}"
PASSWORD_FILE="${BBS1_KEYSTORE_PASSWORD_FILE:-../shell/keystore/password.txt}"
MANIFEST="twa-manifest.json"
APK_VERSION="${BBS1_TWA_VERSION:-$(node -p "require('./$MANIFEST').appVersion" 2>/dev/null || echo 1.1.0)}"
COMPILE_SDK="${BBS1_TWA_COMPILE_SDK:-36}"
TARGET_SDK="${BBS1_TWA_TARGET_SDK:-35}"

if ! command -v "$BUBBLEWRAP_BIN" >/dev/null 2>&1 && [ ! -x "$BUBBLEWRAP_BIN" ]; then
    echo "找不到 Bubblewrap：请安装 bubblewrap-cli，或用 BUBBLEWRAP_BIN 指定路径。" >&2
    exit 1
fi

if [ ! -f "$PASSWORD_FILE" ]; then
    echo "找不到签名口令文件：$PASSWORD_FILE" >&2
    exit 1
fi

export BUBBLEWRAP_KEYSTORE_PASSWORD="$(cat "$PASSWORD_FILE")"
export BUBBLEWRAP_KEY_PASSWORD="$BUBBLEWRAP_KEYSTORE_PASSWORD"

# 从 twa-manifest.json 生成/更新原生工程，保证干净检出也能直接构建。
"$BUBBLEWRAP_BIN" update --skipVersionUpgrade --manifest "$MANIFEST" --directory .

# 自适应图标：模板默认用白色底衬 + 内缩 maskable，圆形/方圆遮罩下会露出白角。
# 这里改成整幅绿底 maskable，保证任何遮罩形状都是绿底白气泡。
ADAPTIVE_ICON="app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"
if [ -f "$ADAPTIVE_ICON" ]; then
    mkdir -p app/src/main/res/drawable app/src/main/res/values
    cp -f tools/ic_launcher_foreground.xml app/src/main/res/drawable/ic_launcher_foreground.xml
    cat > "$ADAPTIVE_ICON" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
XML
    cat > app/src/main/res/values/ic_launcher_background.xml <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#07C160</color>
</resources>
XML
fi

# Bubblewrap 模板会把 SDK 版本拉到最新，这里固定回项目目标值。
if [ -f app/build.gradle ]; then
    perl -0pi -e "s/compileSdkVersion \\d+/compileSdkVersion ${COMPILE_SDK}/g" app/build.gradle
    perl -0pi -e "s/targetSdkVersion \\d+/targetSdkVersion ${TARGET_SDK}/g" app/build.gradle
fi

"$BUBBLEWRAP_BIN" build --skipPwaValidation --manifest "$MANIFEST" --directory .

mkdir -p dist
cp -f app-release-signed.apk "dist/bbs1-twa-${APK_VERSION}.apk"

echo
echo "APK: $ROOT/dist/bbs1-twa-${APK_VERSION}.apk"
echo "大小: $(du -h "$ROOT/dist/bbs1-twa-${APK_VERSION}.apk" | awk '{print $1}')"
echo "SHA-256: $(shasum -a 256 "$ROOT/dist/bbs1-twa-${APK_VERSION}.apk" | awk '{print $1}')"
