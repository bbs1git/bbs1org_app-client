import SwiftUI

struct ContentView: View {
    @ObservedObject private var router = AppRouter.shared
    @Environment(\.scenePhase) private var scenePhase
    @State private var selectedTab = 0

    var body: some View {
        TabView(selection: $selectedTab) {
            WebView(target: router.target)
                .tabItem {
                    Label("论坛", systemImage: "bubble.left.and.bubble.right.fill")
                }
                .tag(0)

            NotificationSettingsView()
                .tabItem {
                    Label("通知设置", systemImage: "bell.badge.fill")
                }
                .tag(1)
        }
        .tint(Color.bbsBrand)
        .task {
            await NotificationAuthorization.requestIfNeeded()
            _ = await NotificationEngine.shared.check(notify: true)
        }
        .onChange(of: router.target.id) { _ in
            selectedTab = 0
        }
        .onChange(of: scenePhase) { phase in
            switch phase {
            case .active:
                BackgroundRefresh.shared.schedule()
                Task {
                    _ = await NotificationEngine.shared.check(notify: true)
                }
            case .background:
                BackgroundRefresh.shared.schedule()
            default:
                break
            }
        }
    }
}

extension Color {
    static let bbsBrand = Color(red: 31.0 / 255.0, green: 136.0 / 255.0, blue: 61.0 / 255.0)
}
