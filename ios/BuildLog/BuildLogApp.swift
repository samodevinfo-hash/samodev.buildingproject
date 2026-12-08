import SwiftUI

@main
struct BuildLogApp: App {
    /// Launch arguments (used for store screenshots):
    ///   -demo             sample data, nothing saved
    ///   -screen <name>    open a screen directly: property | addTask | pdfGate | paywall
    private static let args = ProcessInfo.processInfo.arguments
    static let demo = args.contains("-demo")
    static let startScreen: String? = {
        guard let i = args.firstIndex(of: "-screen"), i + 1 < args.count else { return nil }
        return args[i + 1]
    }()

    @StateObject private var store = Store(demo: BuildLogApp.demo)
    @StateObject private var subs = Subscriptions()
    @StateObject private var ads = AdManager.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
                .environmentObject(subs)
                .environmentObject(ads)
                .tint(Color("AccentColor"))
                .onAppear {
                    if !BuildLogApp.demo { Reminders.requestPermission() }
                    ads.start()
                }
        }
    }
}
