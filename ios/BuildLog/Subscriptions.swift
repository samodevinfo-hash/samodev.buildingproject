import Foundation
import StoreKit

/// StoreKit 2. Create these two auto-renewable subscriptions in App Store Connect,
/// in one subscription group ("BuildLog Pro"):
///   app.buildlog.pro.monthly   (~$2.99)
///   app.buildlog.pro.yearly    (~$19.99, 1-week free-trial introductory offer)
@MainActor
final class Subscriptions: ObservableObject {
    static let monthlyId = "app.buildlog.pro.monthly"
    static let yearlyId = "app.buildlog.pro.yearly"

    @Published private(set) var isPro: Bool = UserDefaults.standard.bool(forKey: "pro")
    @Published private(set) var monthly: Product?
    @Published private(set) var yearly: Product?
    @Published var message: String?

    private var updates: Task<Void, Never>?

    init() {
        updates = Task { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let t) = result { await t.finish() }
                await self?.refresh()
            }
        }
        Task { await load(); await refresh() }
    }

    deinit { updates?.cancel() }

    func load() async {
        do {
            let products = try await Product.products(for: [Self.monthlyId, Self.yearlyId])
            monthly = products.first { $0.id == Self.monthlyId }
            yearly = products.first { $0.id == Self.yearlyId }
        } catch {
            // Products only exist once the app is set up in App Store Connect.
        }
    }

    /// Re-checks entitlements. Also used for "Restore purchases".
    func refresh() async {
        var pro = false
        for await result in Transaction.currentEntitlements {
            if case .verified(let t) = result, t.revocationDate == nil,
               [Self.monthlyId, Self.yearlyId].contains(t.productID) {
                pro = true
            }
        }
        isPro = pro
        UserDefaults.standard.set(pro, forKey: "pro")
    }

    func restore() async {
        try? await AppStore.sync()
        await refresh()
        message = isPro ? "Purchases restored." : "No active subscription found."
    }

    func buy(_ product: Product) async {
        do {
            let result = try await product.purchase()
            if case .success(let verification) = result, case .verified(let t) = verification {
                await t.finish()
            }
            await refresh()
        } catch {
            message = "Purchase failed. Please try again."
        }
    }

    func hasTrial(_ product: Product?) -> Bool {
        product?.subscription?.introductoryOffer?.paymentMode == .freeTrial
    }
}
