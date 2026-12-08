import SwiftUI

let categories = ["HVAC", "Plumbing", "Electrical", "Fire safety", "Elevator", "Roof & exterior", "Cleaning", "General"]
let dueOptions: [(String, Int)] = [("Today", 0), ("1 week", 7), ("1 month", 30), ("3 months", 90), ("6 months", 180), ("1 year", 365)]
let repeatOptions: [(String, Int)] = [("Never", 0), ("Monthly", 30), ("Quarterly", 90), ("6 months", 180), ("Yearly", 365)]

private let dateFmt: DateFormatter = {
    let f = DateFormatter()
    f.dateStyle = .medium
    return f
}()

// MARK: - Root

struct RootView: View {
    @EnvironmentObject var store: Store
    @EnvironmentObject var subs: Subscriptions
    @EnvironmentObject var ads: AdManager
    @State private var path: [Property] = []
    @State private var showPaywall = BuildLogApp.startScreen == "paywall"

    var body: some View {
        VStack(spacing: 0) {
            NavigationStack(path: $path) {
                HomeView(showPaywall: $showPaywall)
                    .navigationDestination(for: Property.self) { p in
                        PropertyView(property: p, showPaywall: $showPaywall)
                    }
            }
            if ads.ready && !subs.isPro && !ads.bannerId.isEmpty {
                BannerAdView(adUnitId: ads.bannerId).frame(height: 50)
            }
        }
        .sheet(isPresented: $showPaywall) { PaywallView() }
        .onAppear {
            if let s = BuildLogApp.startScreen, ["property", "addTask", "pdfGate"].contains(s),
               let first = store.properties.first {
                path = [first]
            }
        }
    }
}

// MARK: - Home

struct HomeView: View {
    @EnvironmentObject var store: Store
    @EnvironmentObject var subs: Subscriptions
    @Binding var showPaywall: Bool
    @State private var adding = false

    var body: some View {
        List {
            if store.properties.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Text("No properties yet").font(.headline)
                    Text("Add a building, then add recurring checks (fire alarm test, boiler service, roof inspection...). BuildLog reminds you and builds the report.")
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 8)
            }
            ForEach(store.properties) { p in
                NavigationLink(value: p) {
                    let open = store.tasks(for: p.id).count
                    let overdue = store.overdueCount(p.id)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(p.name).font(.headline)
                        if !p.address.isEmpty { Text(p.address).font(.caption).foregroundStyle(.secondary) }
                        Text("\(open) open" + (overdue > 0 ? "  •  \(overdue) overdue" : ""))
                            .font(.subheadline)
                            .foregroundStyle(overdue > 0 ? .red : .secondary)
                    }
                    .padding(.vertical, 6)
                }
            }
            if !subs.isPro && !store.properties.isEmpty {
                Text("Free plan: up to \(freeProperties) properties.").font(.caption).foregroundStyle(.secondary)
            }
        }
        .navigationTitle("BuildLog")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button(subs.isPro ? "PRO ✓" : "Go Pro") { showPaywall = true }
            }
            ToolbarItem(placement: .bottomBar) {
                Button {
                    if !subs.isPro && store.properties.count >= freeProperties { showPaywall = true } else { adding = true }
                } label: { HStack(spacing: 6) { Image(systemName: "plus.circle.fill"); Text("Add property") }.font(.headline) }
            }
        }
        .sheet(isPresented: $adding) { AddPropertySheet() }
    }
}

struct AddPropertySheet: View {
    @EnvironmentObject var store: Store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var address = ""

    var body: some View {
        NavigationStack {
            Form {
                TextField("Name", text: $name)
                TextField("Address (optional)", text: $address)
            }
            .navigationTitle("New property")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") { store.addProperty(name: name, address: address); dismiss() }
                        .disabled(name.trimmed.isEmpty)
                }
            }
        }
        .presentationDetents([.medium])
    }
}

// MARK: - Property

struct PropertyView: View {
    @EnvironmentObject var store: Store
    @EnvironmentObject var subs: Subscriptions
    @Environment(\.dismiss) private var dismiss
    let property: Property
    @Binding var showPaywall: Bool
    @State private var addingTask = BuildLogApp.startScreen == "addTask"
    @State private var exportGate = false
    @State private var confirmDelete = false
    @State private var shareURL: URL?
    @State private var noAd = false

    var body: some View {
        let tasks = store.tasks(for: property.id)
        let history = store.history(for: property.id)
        List {
            Section("Open tasks") {
                if tasks.isEmpty { Text("No open tasks. Tap + to add a check or repair.").foregroundStyle(.secondary) }
                ForEach(tasks) { t in
                    let overdue = t.due < Date()
                    VStack(alignment: .leading, spacing: 6) {
                        Text(t.title).font(.headline)
                        Text("\(t.category)  •  \(overdue ? "OVERDUE " : "due ")\(dateFmt.string(from: t.due))\(t.repeatDays > 0 ? "  •  repeats" : "")")
                            .font(.caption)
                            .foregroundStyle(overdue ? .red : .secondary)
                        if !t.notes.isEmpty { Text(t.notes).font(.caption) }
                        HStack {
                            Button("Done") {
                                store.complete(t)
                                AdManager.shared.onTaskCompleted(isPro: subs.isPro)
                            }
                            .buttonStyle(.borderedProminent)
                            Button("Remove", role: .destructive) { store.deleteTask(t.id) }
                                .buttonStyle(.borderless)
                        }
                    }
                    .padding(.vertical, 4)
                }
            }
            Section("Completed log") {
                if history.isEmpty { Text("Nothing completed yet.").foregroundStyle(.secondary) }
                ForEach(history.prefix(15)) { h in
                    Text("\(dateFmt.string(from: h.done))  •  \(h.title) (\(h.category))").font(.caption)
                }
            }
        }
        .navigationTitle(property.name)
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button { if subs.isPro { export() } else { exportGate = true } } label: { Image(systemName: "doc.richtext") }
                Menu {
                    Button("Delete property", role: .destructive) { confirmDelete = true }
                } label: { Image(systemName: "ellipsis.circle") }
            }
            ToolbarItem(placement: .bottomBar) {
                Button { addingTask = true } label: { HStack(spacing: 6) { Image(systemName: "plus.circle.fill"); Text("Add task") }.font(.headline) }
            }
        }
        .sheet(isPresented: $addingTask) { AddTaskSheet(propertyId: property.id) }
        .task {
            if BuildLogApp.startScreen == "pdfGate" {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                exportGate = true
            }
        }
        .sheet(item: $shareURL) { url in ShareSheet(items: [url]) }
        .confirmationDialog("Export PDF report", isPresented: $exportGate, titleVisibility: .visible) {
            Button("Go Pro (unlimited, no ads)") { showPaywall = true }
            Button("Watch an ad to export once") {
                AdManager.shared.showRewarded(onReward: { export() }, onUnavailable: { noAd = true })
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("PDF reports are a Pro feature. You can watch one short ad to export this report once.")
        }
        .alert("No ad available right now. Try again in a minute.", isPresented: $noAd) { Button("OK") {} }
        .alert("Delete \(property.name)?", isPresented: $confirmDelete) {
            Button("Delete", role: .destructive) { store.deleteProperty(property.id); dismiss() }
            Button("Cancel", role: .cancel) {}
        } message: { Text("This removes the property with all its tasks and history from this device. It cannot be undone.") }
    }

    private func export() {
        shareURL = PdfReport.build(property: property, tasks: store.tasks(for: property.id), history: store.history(for: property.id))
    }
}

extension URL: @retroactive Identifiable {
    public var id: String { absoluteString }
}

struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }
    func updateUIViewController(_ vc: UIActivityViewController, context: Context) {}
}

struct AddTaskSheet: View {
    @EnvironmentObject var store: Store
    @Environment(\.dismiss) private var dismiss
    let propertyId: UUID
    @State private var title = BuildLogApp.demo ? "Fire alarm test" : ""
    @State private var category = BuildLogApp.demo ? "Fire safety" : "General"
    @State private var dueDays = 7
    @State private var repeatDays = BuildLogApp.demo ? 30 : 0
    @State private var notes = ""

    var body: some View {
        NavigationStack {
            Form {
                TextField("What needs doing?", text: $title)
                Picker("Category", selection: $category) {
                    ForEach(categories, id: \.self) { Text($0) }
                }
                Picker("Due in", selection: $dueDays) {
                    ForEach(dueOptions, id: \.1) { Text($0.0).tag($0.1) }
                }
                Picker("Repeat", selection: $repeatDays) {
                    ForEach(repeatOptions, id: \.1) { Text($0.0).tag($0.1) }
                }
                TextField("Notes (optional)", text: $notes, axis: .vertical)
            }
            .navigationTitle("New task")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        store.addTask(propertyId: propertyId, title: title, category: category,
                                      dueInDays: dueDays, repeatDays: repeatDays, notes: notes)
                        dismiss()
                    }
                    .disabled(title.trimmed.isEmpty)
                }
            }
        }
    }
}

// MARK: - Paywall

struct PaywallView: View {
    @EnvironmentObject var subs: Subscriptions
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 14) {
                Text("BuildLog Pro").font(.largeTitle.bold())
                if subs.isPro {
                    Text("You are Pro. Thank you!")
                } else {
                    Label("Unlimited properties", systemImage: "building.2")
                    Label("Unlimited PDF reports", systemImage: "doc.richtext")
                    Label("No ads", systemImage: "nosign")
                    Spacer().frame(height: 8)
                    Button {
                        if let p = subs.yearly { Task { await subs.buy(p) } }
                    } label: {
                        Text(yearlyLabel).frame(maxWidth: .infinity).padding(.vertical, 6)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(subs.yearly == nil)
                    Button {
                        if let p = subs.monthly { Task { await subs.buy(p) } }
                    } label: {
                        Text(subs.monthly.map { "\($0.displayPrice) / month" } ?? "Loading…")
                            .frame(maxWidth: .infinity).padding(.vertical, 6)
                    }
                    .buttonStyle(.bordered)
                    .disabled(subs.monthly == nil)
                    Text("Subscriptions renew automatically until cancelled. Manage or cancel any time in Settings > Apple ID > Subscriptions.")
                        .font(.footnote).foregroundStyle(.secondary)
                    Button("Restore purchases") { Task { await subs.restore() } }
                    if let m = subs.message { Text(m).font(.footnote) }
                }
                Spacer()
            }
            .padding(24)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Close") { dismiss() } } }
        }
    }

    private var yearlyLabel: String {
        guard let y = subs.yearly else { return "Loading…" }
        return subs.hasTrial(y) ? "Try 7 days free, then \(y.displayPrice) / year" : "\(y.displayPrice) / year (best value)"
    }
}
