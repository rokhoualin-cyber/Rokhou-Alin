package com.example.data.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.i18n.AppLanguage

object UpdateNotificationHelper {
    const val CHANNEL_ID = "rokhou_app_updates"
    const val NOTIFICATION_ID = 7001
    const val EXTRA_OPEN_UPDATE_DIALOG = "rokhou_open_update_dialog"

    private const val PREFS_NAME = "rokhou_update_state"
    private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version_code"

    fun lastNotifiedVersionCode(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_LAST_NOTIFIED_VERSION, 0)

    fun markVersionNotified(context: Context, versionCode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_NOTIFIED_VERSION, versionCode)
            .apply()
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Mises à jour ROKHOU",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alertes lorsqu'une nouvelle version officielle de ROKHOU WORLD LAUNCHER est disponible."
                    setShowBadge(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Posts an OS notification informing the user that a newer APK version is ready.
     * Respects Android 13+ POST_NOTIFICATIONS permission and avoids duplicate alerts for the same versionCode.
     */
    fun showUpdateAvailableNotification(
        context: Context,
        info: AppUpdateInfo,
        language: AppLanguage = AppLanguage.FR,
        force: Boolean = false
    ): Boolean {
        if (!force && lastNotifiedVersionCode(context) == info.versionCode) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE_DIALOG, true)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pendingIntent = PendingIntent.getActivity(context, NOTIFICATION_ID, openIntent, piFlags)

        val title = when (language) {
            AppLanguage.AR -> "تحديث جديد متوفر (${info.versionName})"
            AppLanguage.EN -> "Update available (${info.versionName})"
            AppLanguage.FR -> "Mise à jour disponible (${info.versionName})"
        }
        val currentSummary = when (language) {
            AppLanguage.AR -> "الحالي: ${BuildConfig.VERSION_NAME} ← الجديد: ${info.versionName}"
            AppLanguage.EN -> "Current: ${BuildConfig.VERSION_NAME} → New: ${info.versionName}"
            AppLanguage.FR -> "Actuelle : ${BuildConfig.VERSION_NAME} → Nouvelle : ${info.versionName}"
        }
        val body = if (info.releaseNotes.isNotBlank()) {
            "$currentSummary\n${info.releaseNotes.take(180)}"
        } else {
            currentSummary
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(currentSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            markVersionNotified(context, info.versionCode)
            true
        }.getOrDefault(false)
    }
}
