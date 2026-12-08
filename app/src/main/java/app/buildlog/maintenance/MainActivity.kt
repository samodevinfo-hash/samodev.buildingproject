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

class MainActivity : ComponentActivity() {

    private lateinit var store: Store
    private lateinit var billing: BillingManager

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val demo = intent.getBooleanExtra("demo", false)
        val screen = intent.getStringExtra("screen")
        store = Store(this, demo)
        billing = BillingManager(this)
        billing.connect()
        Reminders.schedule(this)
        askNotificationPermissionOnce()
        AdManager.init(this)

        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (dark) {
                darkColorScheme(primary = Color(0xFF6FD3B8), secondary = Color(0xFFF2B705))
            } else {
                lightColorScheme(primary = Color(0xFF1F6F5C), secondary = Color(0xFFB88700))
            }
            MaterialTheme(colorScheme = colors) {
                BuildLogApp(store = store, billing = billing, adsReady = AdManager.ready && !billing.isPro, activity = this, startScreen = screen)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        billing.connect() // also re-checks the subscription state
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
