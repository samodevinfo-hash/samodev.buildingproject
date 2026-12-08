import SwiftUI
import UIKit
import IronSource

/// Unity LevelPlay, same light policy as Android:
///  - banner at the bottom for free users
///  - interstitial: every 3rd completed task and >= 3 minutes apart, never on launch
///  - rewarded: optional, user-initiated, unlocks ONE PDF export
/// Keys come from Info.plist (filled from build settings). Empty app key = ads off.
@MainActor
final class AdManager: NSObject, ObservableObject {
    static let shared = AdManager()

    @Published private(set) var ready = false

    private func key(_ name: String) -> String {
        (Bundle.main.object(forInfoDictionaryKey: name) as? String)?.trimmingCharacters(in: .whitespaces) ?? ""
    }
    var appKey: String { key("LevelPlayAppKey") }
    var bannerId: String { key("LevelPlayBannerId") }
    var configured: Bool { !appKey.isEmpty }

    private var interstitial: LPMInterstitialAd?
    private var rewarded: LPMRewardedAd?
    private var lastInterstitial = Date()
    private var completions = 0
    private var started = false
    private var earned = false
    private var pendingReward: (() -> Void)?

    func start() {
        guard configured, !started else { return }
        started = true
        let request = LPMInitRequestBuilder(appKey: appKey).build()
        LevelPlay.initWith(request) { [weak self] _, error in
            Task { @MainActor in
                guard let self else { return }
                if error != nil { self.started = false; return }
                self.createAds()
                self.ready = true
            }
        }
    }

    private func createAds() {
        let i = key("LevelPlayInterstitialId")
        if !i.isEmpty {
            let ad = LPMInterstitialAd(adUnitId: i)
            ad.setDelegate(self)
            ad.loadAd()
            interstitial = ad
        }
        let r = key("LevelPlayRewardedId")
        if !r.isEmpty {
            let ad = LPMRewardedAd(adUnitId: r)
            ad.setDelegate(self)
            ad.loadAd()
            rewarded = ad
        }
    }

    func onTaskCompleted(isPro: Bool) {
        guard !isPro, ready else { return }
        completions += 1
        guard completions % 3 == 0, Date().timeIntervalSince(lastInterstitial) >= 180,
              let ad = interstitial, ad.isAdReady(), let vc = UIApplication.topViewController else { return }
        lastInterstitial = Date()
        ad.showAd(viewController: vc, placementName: nil)
    }

    /// Without configured ads (debug), the export is granted directly so it can be tested.
    func showRewarded(onReward: @escaping () -> Void, onUnavailable: @escaping () -> Void) {
        guard configured else { onReward(); return }
        guard let ad = rewarded, ad.isAdReady(), let vc = UIApplication.topViewController else {
            rewarded?.loadAd()
            onUnavailable()
            return
        }
        earned = false
        pendingReward = onReward
        ad.showAd(viewController: vc, placementName: nil)
    }
}

extension AdManager: LPMInterstitialAdDelegate, LPMRewardedAdDelegate {
    nonisolated func didLoadAd(with adInfo: LPMAdInfo) {}
    nonisolated func didFailToLoadAd(withAdUnitId adUnitId: String, error: Error) {}
    nonisolated func didDisplayAd(with adInfo: LPMAdInfo) {}
    nonisolated func didFailToDisplayAd(with adInfo: LPMAdInfo, error: Error) {
        Task { @MainActor in
            self.pendingReward = nil
            self.interstitial?.loadAd()
            self.rewarded?.loadAd()
        }
    }
    nonisolated func didRewardAd(with adInfo: LPMAdInfo, reward: LPMReward) {
        Task { @MainActor in self.earned = true }
    }
    nonisolated func didCloseAd(with adInfo: LPMAdInfo) {
        Task { @MainActor in
            if self.earned { self.pendingReward?() }
            self.pendingReward = nil
            self.earned = false
            self.interstitial?.loadAd()
            self.rewarded?.loadAd()
        }
    }
}

/// SwiftUI wrapper for the LevelPlay banner.
struct BannerAdView: UIViewRepresentable {
    let adUnitId: String

    func makeUIView(context: Context) -> UIView {
        let container = UIView()
        let config = LPMBannerAdViewConfigBuilder().set(adSize: LPMAdSize.bannerSize()).build()
        let banner = LPMBannerAdView(adUnitId: adUnitId, config: config)
        banner.translatesAutoresizingMaskIntoConstraints = false
        container.addSubview(banner)
        NSLayoutConstraint.activate([
            banner.centerXAnchor.constraint(equalTo: container.centerXAnchor),
            banner.centerYAnchor.constraint(equalTo: container.centerYAnchor),
            banner.widthAnchor.constraint(equalToConstant: 320),
            banner.heightAnchor.constraint(equalToConstant: 50),
        ])
        if let vc = UIApplication.topViewController { banner.loadAd(with: vc) }
        return container
    }

    func updateUIView(_ uiView: UIView, context: Context) {}
}

extension UIApplication {
    static var topViewController: UIViewController? {
        let scene = shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        var top = scene?.windows.first(where: { $0.isKeyWindow })?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}
