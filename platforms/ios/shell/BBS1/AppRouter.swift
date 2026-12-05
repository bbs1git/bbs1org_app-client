import Combine
import Foundation

struct WebTarget: Equatable {
    let id: UUID
    let url: URL

    init(id: UUID = UUID(), url: URL) {
        self.id = id
        self.url = url
    }
}

@MainActor
final class AppRouter: ObservableObject {
    static let shared = AppRouter()
    static let homeURL = URL(string: "https://bbs1.org/")!

    @Published private(set) var target = WebTarget(url: homeURL)

    private init() {}

    func open(_ rawURL: String) {
        guard let url = Self.resolve(rawURL) else {
            target = WebTarget(url: Self.homeURL)
            return
        }
        target = WebTarget(url: url)
    }

    nonisolated static func resolve(_ rawURL: String?, fallback: String? = nil) -> URL? {
        for candidate in [rawURL, fallback] {
            guard let candidate, !candidate.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
                continue
            }
            let value = candidate.trimmingCharacters(in: .whitespacesAndNewlines)
            let url: URL?
            if value.hasPrefix("/") {
                url = URL(string: "https://bbs1.org\(value)")
            } else if value.hasPrefix("http://") || value.hasPrefix("https://") {
                url = URL(string: value)
            } else {
                url = URL(string: "https://bbs1.org/\(value)")
            }
            if let url, isTrusted(url) {
                if url.scheme == "http", var components = URLComponents(url: url, resolvingAgainstBaseURL: false) {
                    components.scheme = "https"
                    if let secureURL = components.url {
                        return secureURL
                    }
                }
                return url
            }
        }
        return nil
    }

    nonisolated static func isTrusted(_ url: URL) -> Bool {
        guard let host = url.host?.lowercased() else {
            return false
        }
        return host == "bbs1.org" || host.hasSuffix(".bbs1.org")
    }
}
