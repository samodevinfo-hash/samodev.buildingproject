package app.buildlog.maintenance

import android.app.Activity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.unity3d.mediation.LevelPlay
import com.unity3d.mediation.LevelPlayAdError
import com.unity3d.mediation.LevelPlayAdInfo
import com.unity3d.mediation.LevelPlayConfiguration
import com.unity3d.mediation.LevelPlayInitError
import com.unity3d.mediation.LevelPlayInitListener
import com.unity3d.mediation.LevelPlayInitRequest
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAd
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAdListener
import com.unity3d.mediation.rewarded.LevelPlayReward
import com.unity3d.mediation.rewarded.LevelPlayRewardedAd
import com.unity3d.mediation.rewarded.LevelPlayRewardedAdListener

/**
 * Unity LevelPlay. Same light policy as before:
 *  - banner: bottom of the screen, free users only
 *  - interstitial: every 3rd completed task AND >= 3 minutes apart, never on launch
 *  - rewarded: optional, user-initiated, unlocks ONE PDF export
 * With no app key configured (debug builds), ads are simply off.
 */
object AdManager {
    private const val MIN_GAP_MS = 3 * 60 * 1000L

    /** True once LevelPlay initialised; the UI shows the banner only then. */
    var ready by mutableStateOf(false)
        private set

    private var interstitial: LevelPlayInterstitialAd? = null
    private var rewarded: LevelPlayRewardedAd? = null
    private var lastInterstitial = System.currentTimeMillis()
    private var completions = 0
    private var started = false

    private var pendingReward: (() -> Unit)? = null
    private var earned = false

    val configured get() = BuildConfig.LP_APP_KEY.isNotBlank()

    fun init(activity: Activity) {
        if (started || !configured) return
        started = true
        val request = LevelPlayInitRequest.Builder(BuildConfig.LP_APP_KEY).build()
        LevelPlay.init(activity.applicationContext, request, object : LevelPlayInitListener {
            override fun onInitSuccess(configuration: LevelPlayConfiguration) {
                createAds()
                ready = true
            }

            override fun onInitFailed(error: LevelPlayInitError) {
                started = false // try again on next launch
            }
        })
    }

    private fun createAds() {
        if (BuildConfig.AD_INTERSTITIAL.isNotBlank()) {
            interstitial = LevelPlayInterstitialAd(BuildConfig.AD_INTERSTITIAL).apply {
                setListener(object : LevelPlayInterstitialAdListener {
                    override fun onAdLoaded(adInfo: LevelPlayAdInfo) {}
                    override fun onAdLoadFailed(error: LevelPlayAdError) {}
                    override fun onAdDisplayed(adInfo: LevelPlayAdInfo) {}
                    override fun onAdDisplayFailed(error: LevelPlayAdError, adInfo: LevelPlayAdInfo) { loadAd() }
                    override fun onAdClosed(adInfo: LevelPlayAdInfo) { loadAd() }
                })
                loadAd()
            }
        }
        if (BuildConfig.AD_REWARDED.isNotBlank()) {
            rewarded = LevelPlayRewardedAd(BuildConfig.AD_REWARDED).apply {
                setListener(object : LevelPlayRewardedAdListener {
                    override fun onAdLoaded(adInfo: LevelPlayAdInfo) {}
                    override fun onAdLoadFailed(error: LevelPlayAdError) {}
                    override fun onAdDisplayed(adInfo: LevelPlayAdInfo) {}
                    override fun onAdRewarded(reward: LevelPlayReward, adInfo: LevelPlayAdInfo) { earned = true }
                    override fun onAdDisplayFailed(error: LevelPlayAdError, adInfo: LevelPlayAdInfo) {
                        pendingReward = null
                        loadAd()
                    }
                    override fun onAdClosed(adInfo: LevelPlayAdInfo) {
                        if (earned) pendingReward?.invoke()
                        pendingReward = null
                        earned = false
                        loadAd()
                    }
                })
                loadAd()
            }
        }
    }

    /** Call after the user completes a task. */
    fun onTaskCompleted(activity: Activity, isPro: Boolean) {
        if (isPro || !ready) return
        completions++
        if (completions % 3 != 0) return
        if (System.currentTimeMillis() - lastInterstitial < MIN_GAP_MS) return
        val ad = interstitial ?: return
        if (!ad.isAdReady()) return
        lastInterstitial = System.currentTimeMillis()
        ad.showAd(activity)
    }

    /**
     * Rewarded ad for one PDF export. If ads are not configured at all (debug build),
     * the export is granted directly so the feature can be tested.
     */
    fun showRewarded(activity: Activity, onReward: () -> Unit, onUnavailable: () -> Unit) {
        if (!configured) { onReward(); return }
        val ad = rewarded
        if (ad == null || !ad.isAdReady()) {
            ad?.loadAd()
            onUnavailable()
            return
        }
        earned = false
        pendingReward = onReward
        ad.showAd(activity)
    }
}
