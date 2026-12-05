import Foundation

enum NotificationPreferences {
    static let intervalKey = "notificationIntervalMinutes"
    static let defaultMinutes = 15
    static let allowedIntervals = [15, 30, 60, 120, 240, 480, 1440]

    static var intervalMinutes: Int {
        get {
            let value = UserDefaults.standard.integer(forKey: intervalKey)
            return allowedIntervals.contains(value) ? value : defaultMinutes
        }
        set {
            UserDefaults.standard.set(
                allowedIntervals.contains(newValue) ? newValue : defaultMinutes,
                forKey: intervalKey
            )
        }
    }

    static func label(for minutes: Int) -> String {
        switch minutes {
        case 60:
            return "每小时"
        case 120:
            return "每 2 小时"
        case 240:
            return "每 4 小时"
        case 480:
            return "每 8 小时"
        case 1440:
            return "每天"
        default:
            return "每 \(minutes) 分钟"
        }
    }
}
