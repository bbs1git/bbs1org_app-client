import Foundation
import UserNotifications
import WebKit

struct NotificationPayload: Decodable, Sendable {
    let ok: Bool
    let login: Bool?
    let uid: Int?
    let username: String?
    let unread: Int?
    let latest: LatestNotification?
    let notificationURL: String?
    let serverTime: Int?

    enum CodingKeys: String, CodingKey {
        case ok
        case login
        case uid
        case username
        case unread
        case latest
        case notificationURL = "notification_url"
        case serverTime = "server_time"
    }
}

struct LatestNotification: Decodable, Sendable {
    let id: Int
    let kind: String?
    let kindLabel: String?
    let content: String?
    let sender: String?
    let topicID: Int?
    let replyID: Int?
    let createdAt: Int?
    let url: String?

    enum CodingKeys: String, CodingKey {
        case id
        case kind
        case kindLabel = "kind_label"
        case content
        case sender
        case topicID = "topic_id"
        case replyID = "reply_id"
        case createdAt = "created_at"
        case url
    }
}

actor NotificationEngine {
    static let shared = NotificationEngine()

    static let baseURL = URL(string: "https://bbs1.org/")!
    static let apiURL = URL(string: "https://bbs1.org/index.php?a=apk_notify_api")!

    private let lastUIDKey = "bbs1_notify_last_uid"
    private let lastIDKey = "bbs1_notify_last_id"
    private let lastUnreadKey = "bbs1_notify_last_unread"

    private init() {}

    func check(notify: Bool = true) async -> Bool {
        let cookie = await cookieHeader()
        guard !cookie.isEmpty else {
            resetBaseline()
            return true
        }

        var request = URLRequest(url: Self.apiURL)
        request.httpMethod = "GET"
        request.cachePolicy = .reloadIgnoringLocalCacheData
        request.timeoutInterval = 20
        request.setValue(cookie, forHTTPHeaderField: "Cookie")
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.setValue("no-cache", forHTTPHeaderField: "Cache-Control")
        request.setValue("bbs1-iOS/1.0", forHTTPHeaderField: "User-Agent")

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await URLSession.shared.data(for: request)
        } catch {
            return false
        }
        guard let http = response as? HTTPURLResponse,
              (200..<300).contains(http.statusCode),
              let payload = try? JSONDecoder().decode(NotificationPayload.self, from: data),
              payload.ok else {
            return false
        }

        guard payload.login == true, let uid = payload.uid, uid > 0 else {
            resetBaseline()
            return true
        }

        let latest = payload.latest
        let latestID = latest?.id ?? 0
        let unread = max(0, payload.unread ?? 0)
        let defaults = UserDefaults.standard
        let lastUID = defaults.object(forKey: lastUIDKey) as? Int ?? -1
        let lastID = defaults.integer(forKey: lastIDKey)
        let baselineChanged = lastUID != uid
        let hasNewNotification = !baselineChanged && latestID > 0 && latestID > lastID

        if hasNewNotification && notify {
            let allowed = NotificationAuthorization.isEnabled(await NotificationAuthorization.currentStatus())
            if allowed, let latest {
                let target = AppRouter.resolve(latest.url, fallback: payload.notificationURL)
                do {
                    try await post(latest, unread: unread, target: target)
                    saveBaseline(uid: uid, latestID: latestID, unread: unread)
                } catch {
                    return false
                }
                return true
            }

            defaults.set(uid, forKey: lastUIDKey)
            defaults.set(unread, forKey: lastUnreadKey)
            return true
        }

        saveBaseline(uid: uid, latestID: latestID, unread: unread)
        return true
    }

    func sendTestNotification() async -> Bool {
        guard NotificationAuthorization.isEnabled(await NotificationAuthorization.currentStatus()) else {
            return false
        }
        let content = UNMutableNotificationContent()
        content.title = "bbs1.org"
        content.body = "测试通知：iOS 客户端通知已开启"
        content.sound = .default
        content.threadIdentifier = "bbs1-notifications"
        content.userInfo = ["url": Self.baseURL.absoluteString]
        let request = UNNotificationRequest(
            identifier: "bbs1-test-\(UUID().uuidString)",
            content: content,
            trigger: nil
        )
        do {
            try await UNUserNotificationCenter.current().add(request)
            return true
        } catch {
            return false
        }
    }

    private func saveBaseline(uid: Int, latestID: Int, unread: Int) {
        let defaults = UserDefaults.standard
        defaults.set(uid, forKey: lastUIDKey)
        defaults.set(latestID, forKey: lastIDKey)
        defaults.set(unread, forKey: lastUnreadKey)
    }

    private func resetBaseline() {
        let defaults = UserDefaults.standard
        defaults.set(-1, forKey: lastUIDKey)
        defaults.set(0, forKey: lastIDKey)
        defaults.set(0, forKey: lastUnreadKey)
    }

    private func cookieHeader() async -> String {
        let cookies: [HTTPCookie] = await withCheckedContinuation { continuation in
            WKWebsiteDataStore.default().httpCookieStore.getAllCookies { cookies in
                continuation.resume(returning: cookies)
            }
        }
        return cookies
            .filter { $0.domain.lowercased().hasSuffix("bbs1.org") }
            .map { "\($0.name)=\($0.value)" }
            .joined(separator: "; ")
    }

    private func post(_ latest: LatestNotification, unread: Int, target: URL?) async throws {
        let kindLabel = latest.kindLabel?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let sender = latest.sender?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let rawContent = latest.content?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""

        var body = rawContent
        if !sender.isEmpty && sender != "系统" {
            body = "\(sender)：\(rawContent)"
        }
        if body.isEmpty {
            body = "你有 \(unread) 条未读通知"
        }

        let content = UNMutableNotificationContent()
        content.title = kindLabel.isEmpty || kindLabel == "通知"
            ? "bbs1.org"
            : "\(kindLabel) · bbs1.org"
        content.body = body
        content.sound = .default
        content.threadIdentifier = "bbs1-notifications"
        content.userInfo = [
            "url": target?.absoluteString ?? Self.baseURL.absoluteString
        ]

        let request = UNNotificationRequest(
            identifier: "bbs1-\(latest.id)",
            content: content,
            trigger: nil
        )
        try await UNUserNotificationCenter.current().add(request)
    }
}
