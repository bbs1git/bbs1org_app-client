# bbs1 iOS 套壳客户端

使用 `WKWebView` 打开 `https://bbs1.org/`，复用站内 Cookie 登录状态，并通过
`BGAppRefreshTask` 定期请求：

```text
https://bbs1.org/index.php?a=apk_notify_api
```

有新通知时由 iOS 发送本地通知。点击通知会回到站内对应主题或通知页。

## 功能

- 论坛页和通知设置页。
- 首次启动请求通知权限。
- 后台检查间隔可选 15、30、60、120、240、480、1440 分钟，最短 15 分钟。
- 前台页面加载、App 回到前台时立即检查。
- 测试通知、系统通知权限入口。
- 只读接口，不把站内通知标记为已读。

## 重要限制

iOS 的 `BGAppRefreshTask` 只是“最早 15 分钟以后可运行”，实际执行时间由系统根据电量、
网络和使用习惯决定，可能延后或不执行。它不是 APNs 即时推送。需要秒级提醒时必须增加
服务端推送。

后台刷新要求使用真机、已开启 Background Modes > Background fetch，并保证设备没有强制
结束 App。模拟器不能可靠验证后台任务。

## 构建

环境要求：

- macOS
- Xcode 15 或更高版本
- iOS 16 或更高版本的真机

```bash
cd app-client/platforms/ios/shell
python3 tools/generate_project.py
open BBS1.xcodeproj
```

在 Xcode 的 Signing & Capabilities 中选择自己的 Team，然后连接真机运行。项目已声明：

- Bundle ID：`org.bbs1.app.ios`
- 后台任务标识：`org.bbs1.app.ios.refresh`
- `UIBackgroundModes`：`fetch`
- `BGTaskSchedulerPermittedIdentifiers`

命令行构建：

```bash
cd app-client/platforms/ios/shell
DEVELOPMENT_TEAM=你的TeamID ./build.sh
```

未提供 `DEVELOPMENT_TEAM` 时只会生成未签名 `.app`，不能直接安装到 iPhone。
签名、描述文件和 App Store 发布仍需 Apple Developer 账号。
