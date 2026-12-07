package app.buildlog.maintenance

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

class MainActivity : ComponentActivity() {

    private lateinit var store: Store
    private lateinit var billing: BillingManager
    private lateinit var consent: ConsentInformation
    private var adsReady by mutableStateOf(false)

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        store = Store(this)
        billing = BillingManager(this)
        billing.connect()
        Reminders.schedule(this)
        askNotificationPermissionOnce()
        startConsentAndAds()

        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (dark) {
                darkColorScheme(primary = Color(0xFF6FD3B8), secondary = Color(0xFFF2B705))
            } else {
                lightColorScheme(primary = Color(0xFF1F6F5C), secondary = Color(0xFFB88700))
            }
            MaterialTheme(colorScheme = colors) {
                BuildLogApp(store = store, billing = billing, adsReady = adsReady && !billing.isPro, activity = this)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        billing.connect() // also re-checks the subscription state
    }

    /** GDPR/UMP consent first; ads are initialised only when Google says requests are allowed. */
    private fun startConsentAndAds() {
        consent = UserMessagingPlatform.getConsentInformation(this)
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            this, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) { initAdsIfAllowed() }
            },
            { initAdsIfAllowed() }
        )
        initAdsIfAllowed() // returning users who already consented
    }

    private fun initAdsIfAllowed() {
        if (consent.canRequestAds()) {
            AdManager.init(this)
            adsReady = true
        }
    }

    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < 33) return
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        if (prefs.getBoolean("asked_notif", false)) return
        prefs.edit().putBoolean("asked_notif", true).apply()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
