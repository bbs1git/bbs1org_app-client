# bbs1 HarmonyOS 套壳客户端

使用 ArkUI `Web` 组件打开 `https://bbs1.org/`，复用站内 Cookie 登录状态，并通过
`WorkSchedulerExtensionAbility` 后台请求现有接口：

```text
https://bbs1.org/index.php?a=apk_notify_api
```

有新通知时由 HarmonyOS 发送系统通知，点击通知会回到对应主题或通知页。

## 环境

- DevEco Studio，支持 HarmonyOS 6.0 / API 20
- HarmonyOS 6.0 真机或模拟器
- 已在 AppGallery Connect 配置签名

本项目复用服务端 `apk_notify` 插件，不需要新增接口。目标设备为 HarmonyOS 6.0，
因为 6.0 才允许 WorkScheduler 使用 15 分钟周期。

## 功能

- 论坛页和通知设置页。
- 通知检查间隔：15、30、60、120、240、480、1440 分钟。
- 前台页面加载、回到前台时立即检查。
- 后台通过 WorkScheduler 检查，点击通知打开站内目标页。
- 测试通知和系统通知权限入口。

## 构建

1. 用 DevEco Studio 打开 `app-client/platforms/harmony/shell`。
2. 在 Project Structure > Signing Configs 配置自动签名。
3. 连接真机，运行 `entry` 模块。
4. 首次启动允许通知权限，然后在“论坛”页登录 bbs1.org。

命令行构建依赖 DevEco 自带的 `hvigorw`、`ohpm` 和 HarmonyOS SDK。本机当前没有安装
DevEco Studio，因此这里提供完整源码工程，未能生成已签名的 `.hap`。

## 限制

WorkScheduler 不是即时推送。系统会根据应用的活跃分组、电量、网络、温度和用户使用习惯
决定实际执行时间，可能晚于设定间隔。需要秒级提醒应接入 Push Kit。
