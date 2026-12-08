import Foundation
import UserNotifications

/// Local notifications only: one reminder per open task, fired at 9:00 on its due day.
enum Reminders {
    static func requestPermission() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound]) { _, _ in }
    }

    static func refresh(store: Store) {
        let center = UNUserNotificationCenter.current()
        center.removeAllPendingNotificationRequests()
        let props = Dictionary(uniqueKeysWithValues: store.properties.map { ($0.id, $0.name) })
        // iOS keeps at most 64 pending notifications; schedule the nearest ones.
        for task in store.tasks.sorted(by: { $0.due < $1.due }).prefix(60) {
            var comps = Calendar.current.dateComponents([.year, .month, .day], from: max(task.due, Date()))
            comps.hour = 9
            let content = UNMutableNotificationContent()
            content.title = task.title
            content.body = "\(props[task.propertyId] ?? "BuildLog") - due today"
            content.sound = .default
            let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
            center.add(UNNotificationRequest(identifier: task.id.uuidString, content: content, trigger: trigger))
        }
    }
}
