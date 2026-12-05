import BackgroundTasks
import UIKit

final class BackgroundRefresh {
    static let shared = BackgroundRefresh()
    static let taskIdentifier = "org.bbs1.app.ios.refresh"

    private var registered = false

    private init() {}

    func register() {
        guard !registered else {
            return
        }
        registered = BGTaskScheduler.shared.register(
            forTaskWithIdentifier: Self.taskIdentifier,
            using: nil
        ) { [weak self] task in
            guard let refreshTask = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            self?.handle(refreshTask)
        }
        if !registered {
            NSLog("bbs1 background refresh registration failed")
        }
    }

    func schedule() {
        BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: Self.taskIdentifier)

        let request = BGAppRefreshTaskRequest(identifier: Self.taskIdentifier)
        let minutes = max(NotificationPreferences.defaultMinutes, NotificationPreferences.intervalMinutes)
        request.earliestBeginDate = Date(timeIntervalSinceNow: TimeInterval(minutes * 60))

        do {
            try BGTaskScheduler.shared.submit(request)
        } catch {
            NSLog("bbs1 background refresh schedule failed: \(error)")
        }
    }

    private func handle(_ task: BGAppRefreshTask) {
        schedule()
        let gate = CompletionGate(task: task)

        let operation = Task {
            let success = await NotificationEngine.shared.check(notify: true)
            gate.complete(success: success)
        }

        task.expirationHandler = {
            operation.cancel()
            gate.complete(success: false)
        }
    }
}

private final class CompletionGate {
    private let lock = NSLock()
    private var completed = false
    private let task: BGAppRefreshTask

    init(task: BGAppRefreshTask) {
        self.task = task
    }

    func complete(success: Bool) {
        lock.lock()
        if completed {
            lock.unlock()
            return
        }
        completed = true
        lock.unlock()
        task.setTaskCompleted(success: success)
    }
}
