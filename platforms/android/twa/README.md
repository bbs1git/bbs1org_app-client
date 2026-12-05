# bbs1.org TWA 客户端

使用 Bubblewrap 将 `https://bbs1.org` 打包为 Android Trusted Web Activity。
运行时由 Chrome 内核加载站点，输入框聚焦、键盘弹起和网页交互与 Chrome 一致。

## 关键配置

- 包名：`org.bbs1.app`
- 启动地址：`https://bbs1.org/?app=1`
- 版本：`1.2.2`，versionCode `7`
- 签名：复用 `platforms/android/shell/keystore/bbs1-release.jks`，别名 `bbs1`
- 图标：站点根目录 `icons/icon-512.png` 与 `icons/icon-maskable-512.png`（仓库内为 `platforms/web/icons/`）
- 通知：开启 TWA notification delegation，配合站点 Web Push 使用

## 构建

需要 Bubblewrap CLI、JDK 17（Bubblewrap 1.28 会校验 17）、Android SDK Platform 36
和 Build Tools 35+。构建前先把 `platforms/web/` 下的 `manifest.webmanifest`、`icons/`
和 `.well-known/assetlinks.json` 部署到 `https://bbs1.org/` 根目录，因为 Bubblewrap
会从 `iconUrl` 拉取图标。

```bash
BUBBLEWRAP_BIN=/path/to/bubblewrap ./app-client/platforms/android/twa/build.sh
```

产物：

```text
app-client/platforms/android/twa/dist/bbs1-twa-1.2.2.apk
```

构建脚本会读取 `platforms/android/shell/keystore/password.txt`，不会把口令写入 APK 或日志。
如果本机 Bubblewrap 的 SDK 校验要求 `androidSdk/bin`，可以先把 SDK 的
`cmdline-tools/latest/bin` 映射到临时 SDK 目录的 `bin/`，再在
`~/.bubblewrap/config.json` 里指向该临时目录。

## 首次上线

1. 将 `platforms/web/` 下的 `manifest.webmanifest`、`icons/` 和
   `.well-known/assetlinks.json` 部署到 `https://bbs1.org/` 根目录。
2. 确认以下地址可访问：
   - `https://bbs1.org/manifest.webmanifest`
   - `https://bbs1.org/.well-known/assetlinks.json`
   - `https://bbs1.org/icons/icon-512.png`
3. 安装 APK 后首次打开会通过 Chrome 校验 Digital Asset Links；校验通过后不显示地址栏。
4. 在 `app_download` 插件后台上传新 APK，并填写版本号和更新说明。

页面头部还需要声明 manifest 与 iOS 图标，`app_experience` 1.4.4 起会在移动端
按需补充以下两行（已有声明时跳过，避免与 `twa_push` 重复）；如果停用这两个
插件，需要由模板补上，否则 Chrome 无法把站点识别为可安装 PWA，TWA 通知代理
也不会生效：

```html
<link rel="manifest" href="/manifest.webmanifest">
<link rel="apple-touch-icon" sizes="180x180" href="/icons/apple-touch-icon.png">
```

nginx 默认的 `location ~ /\. { deny all; }` 会挡住 `.well-known`，需要在站点
`server` 块里显式放行，并给 manifest 设置正确 MIME：

```nginx
location ^~ /.well-known/ {
    allow all;
    try_files $uri =404;
}
location = /manifest.webmanifest {
    default_type application/manifest+json;
    try_files $uri =404;
}
```

线上 bbs1.org 已按此配置部署，仓库内静态文件位于 `platforms/web/`，部署后对应站点
根目录的 `manifest.webmanifest`、`icons/` 和 `.well-known/assetlinks.json`。

## 通知

TWA 不使用原 WebView 壳的 `JobScheduler`。后台通知由站点的 Web Push 插件负责：

- 页面注册 service worker，并向用户申请通知权限；
- 通知订阅写入服务端；
- 新通知写入后进入发送队列，由计划任务调用 Web Push；
- TWA 开启 `enableNotifications` 后，通知由 Android 客户端代理展示。

如果站点未配置 Web Push 或计划任务未运行，TWA 只能在前台页面打开时提醒。

通知插件是 `app/plugins/twa_push`，首次启用会自动生成 VAPID 密钥并建表。用户在
「我的」里点「开启通知」后才会写入订阅。发送由 `cron` 每分钟处理队列，线上已通过
`/etc/cron.d/bbs-site-tasks` 运行 `php index.php cron`。

插件市场条目：`https://bbs1.org/topic/4476`。
