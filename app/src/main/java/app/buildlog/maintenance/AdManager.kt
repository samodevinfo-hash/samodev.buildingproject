package app.buildlog.maintenance

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.OnUserEarnedRewardListener
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Ad policy (kept deliberately light - this is a work tool, not a game):
 *  - banner: bottom of the screen, free users only
 *  - interstitial: at most every 3rd completed task AND >= 3 minutes apart, never on launch
 *  - rewarded: optional, user-initiated, unlocks ONE PDF export
 * Call [init] only after the consent flow says ads may be requested.
 */
object AdManager {
    private const val MIN_GAP_MS = 3 * 60 * 1000L
    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var lastInterstitial = System.currentTimeMillis() // no ad right after launch
    private var completions = 0
    private var started = false

    fun init(ctx: Context) {
        if (started) return
        started = true
        MobileAds.initialize(ctx.applicationContext) {}
        loadInterstitial(ctx.applicationContext)
        loadRewarded(ctx.applicationContext)
    }

    private fun loadInterstitial(ctx: Context) {
        InterstitialAd.load(
            ctx, BuildConfig.AD_INTERSTITIAL, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                }
            })
    }

    private fun loadRewarded(ctx: Context) {
        RewardedAd.load(
            ctx, BuildConfig.AD_REWARDED, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewarded = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewarded = null
                }
            })
    }

    /** Call after the user completes a task. */
    fun onTaskCompleted(activity: Activity, isPro: Boolean) {
        if (isPro || !started) return
        completions++
        if (completions % 3 != 0) return
        if (System.currentTimeMillis() - lastInterstitial < MIN_GAP_MS) return
        val ad = interstitial ?: return
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                loadInterstitial(activity.applicationContext)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitial = null
                loadInterstitial(activity.applicationContext)
            }
        }
        lastInterstitial = System.currentTimeMillis()
        ad.show(activity)
    }

    fun rewardedReady(): Boolean = rewarded != null

    /** [onReward] runs after the ad is closed, only if the user earned the reward. */
    fun showRewarded(activity: Activity, onReward: () -> Unit, onUnavailable: () -> Unit) {
        val ad = rewarded
        if (ad == null) {
            loadRewarded(activity.applicationContext)
            onUnavailable()
            return
        }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewarded = null
                loadRewarded(activity.applicationContext)
                if (earned) onReward()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewarded = null
                loadRewarded(activity.applicationContext)
                onUnavailable()
            }
        }
        ad.show(activity, OnUserEarnedRewardListener { earned = true })
    }
}
