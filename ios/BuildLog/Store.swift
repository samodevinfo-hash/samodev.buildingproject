import Foundation

let dayInterval: TimeInterval = 24 * 60 * 60
let freeProperties = 2

struct Property: Codable, Identifiable, Hashable {
    var id = UUID()
    var name: String
    var address: String
}

struct MTask: Codable, Identifiable, Hashable {
    var id = UUID()
    var propertyId: UUID
    var title: String
    var category: String
    var due: Date
    var repeatDays: Int
    var notes: String
}

struct HistoryItem: Codable, Identifiable, Hashable {
    var id = UUID()
    var propertyId: UUID
    var title: String
    var category: String
    var done: Date
}

/// Offline JSON store; everything stays on the device.
final class Store: ObservableObject {
    @Published private(set) var properties: [Property] = []
    @Published private(set) var tasks: [MTask] = []
    @Published private(set) var history: [HistoryItem] = []

    private struct Snapshot: Codable {
        var properties: [Property]
        var tasks: [MTask]
        var history: [HistoryItem]
    }

    private let url: URL = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        .appendingPathComponent("data.json")

    init(demo: Bool = false) {
        if demo { seedDemo() } else { load() }
    }

    func addProperty(name: String, address: String) {
        properties.append(Property(name: name.trimmed, address: address.trimmed))
        save()
    }

    func deleteProperty(_ id: UUID) {
        properties.removeAll { $0.id == id }
        tasks.removeAll { $0.propertyId == id }
        history.removeAll { $0.propertyId == id }
        save()
    }

    func addTask(propertyId: UUID, title: String, category: String, dueInDays: Int, repeatDays: Int, notes: String) {
        let due = Date().addingTimeInterval(Double(dueInDays) * dayInterval)
        tasks.append(MTask(propertyId: propertyId, title: title.trimmed, category: category,
                           due: due, repeatDays: repeatDays, notes: notes.trimmed))
        save()
    }

    func deleteTask(_ id: UUID) {
        tasks.removeAll { $0.id == id }
        save()
    }

    /// Logs the task as done, then reschedules it (recurring) or removes it.
    func complete(_ task: MTask) {
        history.insert(HistoryItem(propertyId: task.propertyId, title: task.title,
                                   category: task.category, done: Date()), at: 0)
        if let i = tasks.firstIndex(where: { $0.id == task.id }) {
            if task.repeatDays > 0 {
                tasks[i].due = Date().addingTimeInterval(Double(task.repeatDays) * dayInterval)
            } else {
                tasks.remove(at: i)
            }
        }
        save()
    }

    func tasks(for p: UUID) -> [MTask] { tasks.filter { $0.propertyId == p }.sorted { $0.due < $1.due } }
    func history(for p: UUID) -> [HistoryItem] { history.filter { $0.propertyId == p } }
    func overdueCount(_ p: UUID) -> Int { tasks.filter { $0.propertyId == p && $0.due < Date() }.count }
    var dueSoonCount: Int { tasks.filter { $0.due <= Date().addingTimeInterval(dayInterval) }.count }

    private func save() {
        let snap = Snapshot(properties: properties, tasks: tasks, history: Array(history.prefix(500)))
        if let data = try? JSONEncoder().encode(snap) {
            try? data.write(to: url, options: .atomic)
        }
        Reminders.refresh(store: self)
    }

    private func load() {
        guard let data = try? Data(contentsOf: url),
              let snap = try? JSONDecoder().decode(Snapshot.self, from: data) else { return }
        properties = snap.properties
        tasks = snap.tasks
        history = snap.history
    }

    /// Sample data for screenshots (launch argument -demo). Never written to disk.
    private func seedDemo() {
        let a = Property(name: "Maple Court", address: "120 King St W")
        let b = Property(name: "Oak Tower", address: "45 Bay St")
        properties = [a, b]
        let now = Date()
        tasks = [
            MTask(propertyId: a.id, title: "Fire alarm test", category: "Fire safety", due: now.addingTimeInterval(-2 * dayInterval), repeatDays: 30, notes: ""),
            MTask(propertyId: a.id, title: "Boiler service", category: "HVAC", due: now.addingTimeInterval(8 * dayInterval), repeatDays: 365, notes: "Call ABC Heating"),
            MTask(propertyId: a.id, title: "Gutter cleaning", category: "Roof & exterior", due: now.addingTimeInterval(20 * dayInterval), repeatDays: 180, notes: ""),
            MTask(propertyId: b.id, title: "Elevator inspection", category: "Elevator", due: now.addingTimeInterval(5 * dayInterval), repeatDays: 365, notes: ""),
        ]
        history = [
            HistoryItem(propertyId: a.id, title: "HVAC filter change", category: "HVAC", done: now.addingTimeInterval(-3 * dayInterval)),
            HistoryItem(propertyId: a.id, title: "Sprinkler check", category: "Fire safety", done: now.addingTimeInterval(-12 * dayInterval)),
        ]
    }
}

extension String {
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }
}
