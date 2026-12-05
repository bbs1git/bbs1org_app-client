import SwiftUI
import UIKit
import UserNotifications

struct NotificationSettingsView: View {
    @AppStorage(NotificationPreferences.intervalKey)
    private var intervalMinutes = NotificationPreferences.defaultMinutes

    @Environment(\.scenePhase) private var scenePhase
    @State private var authorizationStatus: UNAuthorizationStatus = .notDetermined
    @State private var feedback: String?

    private var notificationsEnabled: Bool {
        NotificationAuthorization.isEnabled(authorizationStatus)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker("检查间隔", selection: $intervalMinutes) {
                        ForEach(NotificationPreferences.allowedIntervals, id: \.self) { minutes in
                            Text(NotificationPreferences.label(for: minutes))
                                .tag(minutes)
                        }
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                } header: {
                    Text("后台检查间隔")
                } footer: {
                    Text("最短 15 分钟。iOS 会根据电量、网络和使用习惯延后后台刷新，实际时间可能晚于设定值；打开应用或加载页面时会立即检查。")
                }

                Section("通知权限") {
                    LabeledContent("当前状态") {
                        Text(statusText)
                            .foregroundStyle(notificationsEnabled ? Color.bbsBrand : Color.secondary)
                    }

                    Button {
                        Task {
                            if authorizationStatus == .denied {
                                NotificationAuthorization.openSystemSettings()
                            } else {
                                authorizationStatus = await NotificationAuthorization.request()
                                feedback = notificationsEnabled ? "通知已开启" : "尚未允许通知"
                            }
                        }
                    } label: {
                        Text(notificationsEnabled ? "重新检查权限" : "允许通知")
                    }

                    Button("发送测试通知") {
                        Task {
                            if !notificationsEnabled {
                                authorizationStatus = await NotificationAuthorization.request()
                            }
                            let sent = await NotificationEngine.shared.sendTestNotification()
                            feedback = sent ? "测试通知已发送" : "请先允许通知权限"
                        }
                    }
                }

                Section("使用说明") {
                    Text("先在“论坛”页登录 bbs1.org。客户端复用 WebView 登录状态，不会在通知设置里再次要求账号密码。收到新回复、提及或私信时，会由 iOS 发送本地通知。")
                    Text("后台刷新不是即时推送。需要秒级提醒时，应改为 APNs 服务端推送。")
                        .foregroundStyle(.secondary)
                }

                if let feedback {
                    Section {
                        Text(feedback)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .navigationTitle("通知设置")
            .task {
                authorizationStatus = await NotificationAuthorization.currentStatus()
            }
            .onChange(of: intervalMinutes) { newValue in
                guard NotificationPreferences.allowedIntervals.contains(newValue) else {
                    intervalMinutes = NotificationPreferences.defaultMinutes
                    return
                }
                NotificationPreferences.intervalMinutes = newValue
                BackgroundRefresh.shared.schedule()
                feedback = "已改为\(NotificationPreferences.label(for: newValue))"
            }
            .onChange(of: scenePhase) { phase in
                guard phase == .active else {
                    return
                }
                Task {
                    authorizationStatus = await NotificationAuthorization.currentStatus()
                }
            }
        }
    }

    private var statusText: String {
        switch authorizationStatus {
        case .authorized, .provisional, .ephemeral:
            return "已开启"
        case .denied:
            return "已关闭"
        case .notDetermined:
            return "未选择"
        @unknown default:
            return "未知"
        }
    }
}
