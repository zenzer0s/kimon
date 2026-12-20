package com.zenzeros.kimon

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.zenzeros.kimon.service.step.StepCounterService
import com.zenzeros.kimon.service.step.StepSyncScheduler
import com.zenzeros.kimon.ui.KimonApp
import com.zenzeros.kimon.update.UpdateChecker
import com.zenzeros.kimon.widget.DailyStepsWidgetProvider
import com.zenzeros.kimon.widget.FocusHeatmapWidgetProvider
import com.zenzeros.kimon.widget.LastNightSleepWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    @Volatile
    private var contentReady = false

    // Deep-link target from a notification tap (e.g. "sleep"); consumed by KimonApp.
    private var pendingNavTarget by mutableStateOf<String?>(null)

    private var notificationPermissionChecked = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Notifications degrade gracefully if denied; nothing to do here. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !contentReady }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        maybeRequestNotificationPermission()

        // Throttled check for a newer stable release on GitHub; notifies if found.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { UpdateChecker.checkForUpdate(applicationContext) }
        }

        pendingNavTarget = intent?.getStringExtra(EXTRA_NAVIGATE_TO)
        setContent {
            KimonApp(
                onContentReady = { contentReady = true },
                navTarget = pendingNavTarget,
                onNavTargetHandled = { pendingNavTarget = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNavTarget = intent.getStringExtra(EXTRA_NAVIGATE_TO)
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch(Dispatchers.IO) {
            val kimonApp = applicationContext as? KimonApplication ?: return@launch
            try {
                val settings = kimonApp.userSettingsRepository
                if (settings.stepCounterEnabled.first() &&
                    kimonApp.stepCounterManager.hasPermission()
                ) {
                    if (settings.stepLiveNotificationEnabled.first()) {
                        StepSyncScheduler.cancel(kimonApp)
                        StepCounterService.start(kimonApp)
                        // Upgrade to 0us real-time updates while the app is open on screen
                        kimonApp.stepCounterManager.setForegroundActive(true)
                    } else {
                        StepCounterService.stop(kimonApp)
                        // Real-time 0us listening while app is open; periodic 30-min sync + 00:01
                        // midnight anchor keeps widgets & Room fresh at 0 MB idle RAM.
                        kimonApp.stepCounterManager.setForegroundActive(true)
                        StepSyncScheduler.schedule(kimonApp)
                    }
                }
            } catch (_: Exception) {}

            // Re-verify Google Sleep API registration (throttled) and reconcile missed nights / HC sync
            try {
                kimonApp.sleepMonitorManager.ensureRegisteredIfEnabled(kimonApp.userSettingsRepository)
            } catch (_: Exception) {}

            try {
                kimonApp.sleepRepository.reconcileRecentSleep()
            } catch (_: Exception) {}
        }
    }

    override fun onStop() {
        super.onStop()
        val kimonApp = applicationContext as? KimonApplication ?: return
        kimonApp.applicationScope.launch {
            try {
                // Automatically downgrades to 10s batching if StepCounterService is active,
                // or unregisters completely for 0 MB idle RAM if live notification is off.
                kimonApp.stepCounterManager.setForegroundActive(false)
            } catch (_: Exception) {}
        }
    }

    private var lastWidgetRefreshMs: Long = 0L

    override fun onResume() {
        super.onResume()
        // In-app session/sleep writes already push-update widgets directly; throttle resume refreshes
        // to avoid redundant Room reads & bitmap IPC on every app switch.
        val now = System.currentTimeMillis()
        if (now - lastWidgetRefreshMs >= WIDGET_RESUME_REFRESH_INTERVAL_MS) {
            lastWidgetRefreshMs = now
            LastNightSleepWidgetProvider.updateAllWidgets(this)
            FocusHeatmapWidgetProvider.updateAllWidgets(this)
            DailyStepsWidgetProvider.updateAllWidgets(this)
        }
    }

    /**
     * Ask for POST_NOTIFICATIONS once on first launch (Android 13+). The pomodoro
     * timer, sleep summaries and step counter all rely on notifications, so without
     * this a fresh install silently shows nothing.
     */
    private fun maybeRequestNotificationPermission() {
        if (notificationPermissionChecked) return
        notificationPermissionChecked = true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return

        val prefs = getSharedPreferences(PERM_PREFS, MODE_PRIVATE)
        val alreadyAsked = prefs.getBoolean(KEY_NOTIF_PERMISSION_ASKED, false)
        // Ask on the first launch, or again while the system is still willing to
        // show the dialog (i.e. the user hasn't permanently dismissed it).
        if (!alreadyAsked || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            prefs.edit().putBoolean(KEY_NOTIF_PERMISSION_ASKED, true).apply()
            try {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } catch (_: Exception) {
                // Ignore - permission just stays ungranted
            }
        }
    }

    companion object {
        const val EXTRA_NAVIGATE_TO = "navigate_to"
        private const val PERM_PREFS = "kimon_permission_prefs"
        private const val KEY_NOTIF_PERMISSION_ASKED = "post_notifications_asked"
        private const val WIDGET_RESUME_REFRESH_INTERVAL_MS = 30 * 60 * 1000L
    }
}
