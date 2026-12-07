# bbs1 Android 套壳客户端

把 `https://bbs1.org` 装进原生 WebView，并在有新通知时由客户端发系统通知。

## 工作方式

- 首次打开后在 WebView 里正常登录 `bbs1.org`，登录 Cookie 由 WebView 保存。
- 前台每完成一次页面加载，立即检查一次未读通知。
- 后台由 `JobScheduler` 每 15 分钟检查一次，使用同一份 WebView Cookie 调接口：
  `https://bbs1.org/index.php?a=apk_notify_api`
- 接口返回最新未读通知 ID。ID 比上次记录的大时，发 Android 通知；点击通知回到站内对应主题或通知页。
- 首页（`app_experience` 上报 `setRoot(true)`，或 URL 是站点首页时兜底）支持原生下拉刷新：
  页面在顶部继续向下拖，松手后以 `LOAD_NO_CACHE` 重新加载当前首页，忽略 WebView 缓存。

这不是 FCM 真推送：系统省电策略可能让后台检查延迟，Android 15 分钟是系统允许的最短周期。需要秒级推送时应改接 FCM 或厂商推送。

## 服务端插件

接口由 `app/plugins/apk_notify` 提供。部署插件文件后，在后台「插件」页同步并启用「安卓通知接口」。

接口只读，不会把通知标记为已读。未登录返回 `login:false`，登录后返回：

```json
{
  "ok": true,
  "login": true,
  "uid": 2,
  "unread": 3,
  "latest": {
    "id": 735,
    "kind": "mention",
    "kind_label": "提及",
    "content": "在主题《...》中提到你：...",
    "sender": "alice",
    "url": "index.php?a=topic&id=123",
    "created_at": 1795572174
  },
  "notification_url": "index.php?a=user&id=2&tab=notifications"
}
```

## 构建

```bash
cd app-client/platforms/android/shell
./build.sh
```

产物在 `dist/bbs1-1.2.8.apk`。

应用图标为微信风格绿底（`#07C160`）白色气泡，矢量源在
`app-client/platforms/web/icons/svg/icon.svg`，
渲染出的 `tools/icon-master.png` 是 1024px 主图。构建时会自动缩放到各屏幕密度，
替换图标只需重新生成这个 1024px 主图。
通知栏的小图标与通知大图标都复用这张主图（绿底白色气泡），不再单独使用白色铃铛。

默认使用本机 Android SDK：

- `ANDROID_HOME`，或
- `/opt/homebrew/share/android-commandlinetools`

也可以显式指定：

```bash
ANDROID_HOME=/path/to/android-sdk BUILD_TOOLS=/path/to/build-tools/35.0.0 ./build.sh
```

首次构建会生成 `keystore/bbs1-release.jks`，随机口令写入 `keystore/password.txt`。
也可用 `BBS1_KEYSTORE_PASSWORD` 覆盖。这个证书和口令要保留好，后续覆盖安装必须使用同一证书。

## 安装说明

- Android 13 及以上首次启动会请求通知权限，必须允许。
- 需要先登录，未登录时客户端不会轮询通知。
- 通知点击打开站内主题或通知页。
- 外部链接和文件下载会交给系统浏览器；文件选择使用系统文件选择器，可上传头像、附件和图片。
