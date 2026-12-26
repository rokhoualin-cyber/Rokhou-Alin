package com.example.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.SubscriptionEntity
import com.example.i18n.AppLanguage
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.rokhouFocusFrame
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SoftGold
import com.example.ui.viewmodel.DiagnosticsReport

@Composable
fun DiagnosticsScreen(
    language: AppLanguage,
    diagnostics: DiagnosticsReport,
    subscriptions: List<SubscriptionEntity>,
    logs: List<DiagnosticLogEntity>,
    isDefaultLauncher: Boolean,
    economyMode: Boolean,
    onRunDiagnostics: () -> Unit,
    onClearCache: () -> Unit,
    onResetSettingsPreserveSubs: () -> Unit,
    onToggleEconomyMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var showResetConfirm by remember { mutableStateOf(false) }
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    val deviceSnap = remember {
        com.example.data.launcher.DeviceMonitorHelper.captureSnapshot(context)
    }
    val deviceRamInfo = deviceSnap.totalRamMb to deviceSnap.availableRamMb

    LaunchedEffect(Unit) {
        onRunDiagnostics()
    }

    val title = when (language) {
        AppLanguage.AR -> "التشخيص ومعلومات الجهاز"
        AppLanguage.EN -> "Diagnostics & Device Info"
        AppLanguage.FR -> "Diagnostic & Appareil"
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("diagnostics_screen")
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Speed, contentDescription = null, tint = SoftGold, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = SilverCrisp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SkyBlueBright
                    )
                }
            }
        }

        // Device & Launcher Info
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = SkyBlueBright)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (language) { AppLanguage.AR -> "معلومات الجهاز والنظام"; AppLanguage.EN -> "Device & System"; AppLanguage.FR -> "Appareil & Système" },
                            style = MaterialTheme.typography.titleSmall,
                            color = SoftGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    InfoRow(when (language) { AppLanguage.AR -> "الطراز"; AppLanguage.EN -> "Model"; AppLanguage.FR -> "Modèle" }, "${Build.MANUFACTURER} ${Build.MODEL}")
                    InfoRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    InfoRow(
                        when (language) { AppLanguage.AR -> "المشغّل الافتراضي"; AppLanguage.EN -> "Default Home"; AppLanguage.FR -> "Accueil par défaut" },
                        if (isDefaultLauncher) "ROKHOU WORLD LAUNCHER" else when (language) { AppLanguage.AR -> "غير مفعّل"; AppLanguage.EN -> "Not set"; AppLanguage.FR -> "Non défini" }
                    )
                    InfoRow(
                        when (language) { AppLanguage.AR -> "الوضع الاقتصادي"; AppLanguage.EN -> "Economy Mode"; AppLanguage.FR -> "Mode économie" },
                        if (economyMode) when (language) { AppLanguage.AR -> "مفعّل"; AppLanguage.EN -> "Enabled"; AppLanguage.FR -> "Activé" }
                        else when (language) { AppLanguage.AR -> "معطّل"; AppLanguage.EN -> "Off"; AppLanguage.FR -> "Désactivé" }
                    )
                    OutlinedButton(
                        onClick = { onToggleEconomyMode(!economyMode) },
                        modifier = Modifier
                            .rokhouFocusFrame(cornerRadius = 24.dp, selected = economyMode)
                            .testTag("diag_economy_mode_toggle")
                    ) {
                        Text(
                            when (language) {
                                AppLanguage.AR -> if (economyMode) "تعطيل الوضع الاقتصادي" else "تفعيل الوضع الاقتصادي (توفير الذاكرة)"
                                AppLanguage.EN -> if (economyMode) "Disable Economy Mode" else "Enable Economy Mode (Save RAM)"
                                AppLanguage.FR -> if (economyMode) "Désactiver le mode économie" else "Activer le mode économie (RAM)"
                            }
                        )
                    }
                }
            }
        }

        // Memory, Cache & Network Probes
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = SkyBlueBright)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (language) { AppLanguage.AR -> "الذاكرة والشبكة والتخزين المؤقت"; AppLanguage.EN -> "Memory, Cache & Network"; AppLanguage.FR -> "Mémoire, Cache & Réseau" },
                            style = MaterialTheme.typography.titleSmall,
                            color = SoftGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    InfoRow(
                        when (language) { AppLanguage.AR -> "ذاكرة التطبيق (Heap)"; AppLanguage.EN -> "App Heap"; AppLanguage.FR -> "Heap app" },
                        "${diagnostics.memoryUsedMb} MB / ${diagnostics.memoryMaxMb} MB"
                    )
                    if (deviceRamInfo.first > 0L) {
                        InfoRow(
                            when (language) { AppLanguage.AR -> "ذاكرة الجهاز (RAM)"; AppLanguage.EN -> "Device RAM"; AppLanguage.FR -> "RAM appareil" },
                            "${deviceRamInfo.second} MB libre / ${deviceRamInfo.first} MB"
                        )
                    }
                    if (deviceSnap.totalStorageGb > 0f) {
                        InfoRow(
                            when (language) { AppLanguage.AR -> "التخزين المتاح"; AppLanguage.EN -> "Available Storage"; AppLanguage.FR -> "Stockage libre" },
                            String.format(java.util.Locale.US, "%.1f GB / %.1f GB", deviceSnap.availableStorageGb, deviceSnap.totalStorageGb)
                        )
                    }
                    InfoRow(
                        when (language) { AppLanguage.AR -> "حجم الملفات المؤقتة"; AppLanguage.EN -> "Cache Size"; AppLanguage.FR -> "Taille du cache" },
                        "${diagnostics.cacheSizeKb} KB"
                    )
                    InfoRow(
                        when (language) { AppLanguage.AR -> "الاتصال"; AppLanguage.EN -> "Connectivity"; AppLanguage.FR -> "Connectivité" },
                        if (diagnostics.isOnline) "${diagnostics.transportLabel} • OK" else "Offline"
                    )
                    InfoRow(
                        when (language) { AppLanguage.AR -> "اختبار الشبكة"; AppLanguage.EN -> "Probe"; AppLanguage.FR -> "Sonde HTTP" },
                        diagnostics.httpProbeStatus + (diagnostics.httpLatencyMs?.let { " (${it}ms)" }.orEmpty())
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunDiagnostics,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary),
                            modifier = Modifier.testTag("diag_run_button")
                        ) {
                            Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(when (language) { AppLanguage.AR -> "فحص الآن"; AppLanguage.EN -> "Run Probe"; AppLanguage.FR -> "Tester" })
                        }
                        OutlinedButton(
                            onClick = { showClearCacheConfirm = true },
                            modifier = Modifier.testTag("diag_clear_cache_button")
                        ) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(when (language) { AppLanguage.AR -> "تنظيف الكاش"; AppLanguage.EN -> "Clean Cache"; AppLanguage.FR -> "Vider cache" })
                        }
                    }
                }
            }
        }

        // Subscriptions Health Summary
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Subscriptions, contentDescription = null, tint = SkyBlueBright)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (language) { AppLanguage.AR -> "حالة الاشتراكات (${subscriptions.size})"; AppLanguage.EN -> "Subscriptions Health (${subscriptions.size})"; AppLanguage.FR -> "Santé des abonnements (${subscriptions.size})" },
                            style = MaterialTheme.typography.titleSmall,
                            color = SoftGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (subscriptions.isEmpty()) {
                        Text(
                            when (language) { AppLanguage.AR -> "لم يتم إضافة أي اشتراك بعد."; AppLanguage.EN -> "No subscriptions added yet."; AppLanguage.FR -> "Aucun abonnement configuré." },
                            color = SilverMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        subscriptions.forEach { sub ->
                            val statusText = "${sub.type} • ${sub.status} (${sub.channelsCount} Live / ${sub.moviesCount} VOD)"
                            InfoRow(sub.name, statusText)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.testTag("diag_reset_settings_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when (language) {
                                AppLanguage.AR -> "إعادة ضبط الإعدادات (مع حفظ الاشتراكات)"
                                AppLanguage.EN -> "Reset Settings (Keep Subscriptions)"
                                AppLanguage.FR -> "Réinitialiser réglages (garder abonnements)"
                            }
                        )
                    }
                }
            }
        }

        // Redacted Logs
        item {
            Text(
                text = when (language) { AppLanguage.AR -> "سجل التشخيص المحمي (دون كلمات مرور)"; AppLanguage.EN -> "Redacted Diagnostic Logs"; AppLanguage.FR -> "Journaux de diagnostic (protégés)" },
                style = MaterialTheme.typography.titleSmall,
                color = SoftGold,
                fontWeight = FontWeight.Bold
            )
        }
        items(logs.take(30), key = { it.id }) { log ->
            RoyalGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                Column {
                    Text(
                        text = "[${log.level}] ${log.source}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (log.level == "ERROR") SoftGold else SkyBlueBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = log.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverCrisp
                    )
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = {
                Text(
                    when (language) {
                        AppLanguage.AR -> "إعادة ضبط الإعدادات فقط"
                        AppLanguage.EN -> "Reset Settings Only"
                        AppLanguage.FR -> "Réinitialiser les réglages"
                    }
                )
            },
            text = {
                Text(
                    when (language) {
                        AppLanguage.AR -> "سيتم إعادة المظهر وإعدادات المشغل للافتراضي دون حذف أي اشتراك أو مفضلة أو سجل."
                        AppLanguage.EN -> "Appearance and player settings will reset to defaults. Subscriptions, favorites, and history stay untouched."
                        AppLanguage.FR -> "L'apparence et le lecteur seront réinitialisés. Vos abonnements, favoris et historique seront conservés."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetSettingsPreserveSubs()
                    },
                    modifier = Modifier.testTag("confirm_reset_settings_button")
                ) {
                    Text(when (language) { AppLanguage.AR -> "تأكيد"; AppLanguage.EN -> "Confirm"; AppLanguage.FR -> "Confirmer" })
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(when (language) { AppLanguage.AR -> "إلغاء"; AppLanguage.EN -> "Cancel"; AppLanguage.FR -> "Annuler" })
                }
            }
        )
    }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            title = {
                Text(
                    when (language) {
                        AppLanguage.AR -> "تنظيف الملفات المؤقتة فقط"
                        AppLanguage.EN -> "Safe Cache Cleanup"
                        AppLanguage.FR -> "Nettoyage sûr du cache"
                    }
                )
            },
            text = {
                Text(
                    when (language) {
                        AppLanguage.AR -> "سيتم مسح ملفات الكاش المؤقتة والصور المخزنة مؤقتاً فقط. لن تُحذف اشتراكات IPTV أو المفضلة أو السجل أو بيانات التطبيقات الأخرى."
                        AppLanguage.EN -> "Only temporary app cache and cached thumbnails will be cleared. IPTV subscriptions, favorites, history, and other apps' data will NOT be touched."
                        AppLanguage.FR -> "Seul le cache temporaire sera effacé. Vos abonnements IPTV, favoris et historique restent intacts."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheConfirm = false
                        onClearCache()
                    },
                    modifier = Modifier.testTag("confirm_clear_cache_button")
                ) {
                    Text(when (language) { AppLanguage.AR -> "تنظيف آمن"; AppLanguage.EN -> "Clean"; AppLanguage.FR -> "Nettoyer" })
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheConfirm = false }) {
                    Text(when (language) { AppLanguage.AR -> "إلغاء"; AppLanguage.EN -> "Cancel"; AppLanguage.FR -> "Annuler" })
                }
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SilverMuted, modifier = Modifier.weight(0.45f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = SilverCrisp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.55f))
    }
}
