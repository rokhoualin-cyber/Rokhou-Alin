package com.example.data.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Checks for an official app update quietly after device / Android TV boot.
 * Never launches an Activity, never blocks boot, and gracefully ignores offline state.
 */
class BootUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != "android.intent.action.QUICKBOOT_POWERON") {
            return
        }
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (!hasInternet(appContext)) return@launch
                val prefs = UserPreferencesRepository(appContext)
                val settings = prefs.settingsFlow.first()
                if (!settings.autoCheckUpdates || settings.updateManifestUrl.isBlank()) return@launch

                val result = UpdateManager(appContext).checkForUpdates(settings.updateManifestUrl)
                prefs.markUpdateCheck()
                if (result is UpdateCheckResult.Available &&
                    result.info.versionCode != settings.deferredVersionCode
                ) {
                    UpdateNotificationHelper.showUpdateAvailableNotification(
                        context = appContext,
                        info = result.info,
                        language = settings.language
                    )
                }
            } catch (_: Throwable) {
                // Offline or transient error at boot must never crash or disturb the launcher.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun hasInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
