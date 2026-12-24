package com.example.ui.screens

import com.example.ui.components.dpadKeyboardOnOk
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.DiagnosticLogEntity
import com.example.data.prefs.AudioLangPref
import com.example.data.prefs.InterfaceMode
import com.example.data.prefs.PlayerEnginePref
import com.example.data.prefs.SubtitleLangPref
import com.example.data.prefs.UserSettings
import com.example.data.prefs.VideoQualityPref
import com.example.data.services.AdminDashboardSnapshot
import com.example.data.services.AppUpdateInfo
import com.example.data.services.UpdateCheckResult
import com.example.data.services.UpdateInstallState
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.components.CompatiblePlatformsStrip
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.resolveBackdropDrawable
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalGradients
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusEmerald
import com.example.ui.viewmodel.DiagnosticsReport
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: UserSettings,
    parentalUnlocked: Boolean,
    updateResult: UpdateCheckResult,
    diagnostics: DiagnosticsReport = DiagnosticsReport(),
    totalCatalogItems: Int = 0,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateLightTheme: (Boolean) -> Unit,
    onOpenWallpaperLibrary: () -> Unit,
    onResetOriginalBackdrop: () -> Unit,
    onUpdateAutoRotateWallpaper: (Boolean) -> Unit = {},
    onUpdateInterfaceMode: (InterfaceMode) -> Unit,
    onUpdateIntroAnim: (Boolean) -> Unit,
    onUpdateVideoQuality: (VideoQualityPref) -> Unit,
    onUpdatePlayerEngine: (PlayerEnginePref) -> Unit,
    onUpdateAudioLang: (AudioLangPref) -> Unit,
    onUpdateSubtitleLang: (SubtitleLangPref) -> Unit,
    onUpdateNetworkTimeout: (Int) -> Unit,
    onUpdateAutoReconnect: (Boolean) -> Unit,
    onUpdateAllowMetered: (Boolean) -> Unit,
    onUpdateProfileName: (String) -> Unit,
    onUpdateNotifications: (Boolean) -> Unit,
    onUpdateAutoUpdates: (Boolean) -> Unit,
    onUpdateBlockAdult: (Boolean) -> Unit,
    onUpdateProtectSensitive: (Boolean) -> Unit,
    onSetPin: suspend (String) -> Unit,
    onVerifyPin: suspend (String) -> Boolean,
    onLockParental: () -> Unit,
    onRemovePin: () -> Unit,
    onClearCache: () -> Unit,
    onExportBackup: (Uri, String, Boolean) -> Unit,
    onImportBackup: (Uri, String) -> Unit,
    onUpdateManifestUrl: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onDeferUpdate: (Int) -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenQrTransfer: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenAdmin: () -> Unit,
    isDefaultLauncher: Boolean = false,
    onAddUserProfile: (String) -> Unit = {},
    onRemoveUserProfile: (String) -> Unit = {},
    onUpdateEconomyMode: (Boolean) -> Unit = {},
    onOpenHomeSettings: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onReplayIntro: () -> Unit = {},
    onUpdateIntroDurationSec: (Int) -> Unit = {},
    onUpdateScreensaver: (Boolean, Int?) -> Unit = { _, _ -> },
    onPreviewScreensaver: () -> Unit = {},
    onUpdateFontScale: (Float) -> Unit = {},
    onUpdateReduceEffects: (Boolean) -> Unit = {},
    onUpdateWeatherCity: (String) -> Unit = {},
    onUpdateSmartSuggestions: (Boolean) -> Unit = {},
    onUpdateNewEpisodeReminders: (Boolean) -> Unit = {},
    onExportLauncherConfigJson: (suspend () -> String)? = null,
    onImportLauncherConfigJson: ((String) -> Unit)? = null,
    onResetSafeSettings: (() -> Unit)? = null,
    onCheckUpdatesWithUrl: ((String) -> Unit)? = null,
    updateInstallState: UpdateInstallState = UpdateInstallState(),
    onDownloadAndInstallUpdate: ((AppUpdateInfo) -> Unit)? = null,
    onOpenUnknownSourcesSettings: (() -> Unit)? = null,
    onRetryLaunchVerifiedApk: (() -> Unit)? = null
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncherJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && onExportLauncherConfigJson != null) {
            scope.launch {
                runCatching {
                    val json = onExportLauncherConfigJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }
    val importLauncherJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && onImportLauncherConfigJson != null) {
            scope.launch {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    if (!raw.isNullOrBlank()) {
                        onImportLauncherConfigJson(raw)
                    }
                }
            }
        }
    }

    var profileDraft by remember(settings.profileName) { mutableStateOf(settings.profileName) }
    var manifestDraft by remember(settings.updateManifestUrl) { mutableStateOf(settings.updateManifestUrl) }

    var showCreatePinDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    var showBackupExportDialog by remember { mutableStateOf(false) }
    var showBackupImportDialog by remember { mutableStateOf(false) }
    var pendingBackupPass by remember { mutableStateOf("") }
    var includeHistoryInBackup by remember { mutableStateOf(true) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val createDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && pendingBackupPass.length >= 6) {
            onExportBackup(uri, pendingBackupPass, includeHistoryInBackup)
            pendingBackupPass = ""
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showBackupImportDialog = true
        }
    }

    val isSensitiveLocked = settings.parentalPinConfigured && settings.protectSensitiveSettings && !parentalUnlocked

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.SETTINGS,
                title = strings.menuSettings,
                subtitle = "${settings.language.label} • ${settings.interfaceMode.name}"
            )
        }

        if (isSensitiveLocked) {
            item {
                RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Paramètres sensibles verrouillés", style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("Déverrouillez avec votre code PIN pour modifier sécurité, sauvegardes et abonnements.", color = SilverText)
                        }
                        Button(
                            onClick = { showUnlockDialog = true },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("settings_unlock_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.unlock)
                        }
                    }
                }
            }
        }

        // Appearance, Themes & Language
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.settingsAppearance, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)

                    OutlinedTextField(
                        value = profileDraft,
                        onValueChange = { profileDraft = it },
                        label = {
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "اسم الملف الشخصي (أو إضافة ملف جديد)"
                                    AppLanguage.EN -> "Profile name (or add new profile)"
                                    AppLanguage.FR -> "Nom du profil (ou ajouter)"
                                }
                            )
                        },
                        trailingIcon = {
                            TextButton(
                                onClick = {
                                    val clean = profileDraft.trim()
                                    if (clean.isNotEmpty()) {
                                        onAddUserProfile(clean)
                                        onUpdateProfileName(clean)
                                    }
                                },
                                modifier = Modifier.dpadKeyboardOnOk().testTag("settings_profile_save_btn")
                            ) { Text("OK", color = SkyBlueGlow) }
                        },
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_profile_input")
                    )

                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(settings.userProfiles) { prof ->
                            FilterChip(
                                selected = settings.profileName.equals(prof, ignoreCase = true),
                                onClick = {
                                    profileDraft = prof
                                    onUpdateProfileName(prof)
                                },
                                label = { Text(prof) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_profile_chip_${prof.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    Text("Langue (FR / AR RTL / EN)", color = SilverText, style = MaterialTheme.typography.bodyMedium)
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppLanguage.entries) { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { onUpdateLanguage(lang) },
                                label = { Text(lang.label) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_lang_${lang.name}")
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Thème clair Ivoire Royal", color = SilverCrisp)
                        Switch(
                            checked = settings.isLightIvoryTheme,
                            onCheckedChange = onUpdateLightTheme,
                            modifier = Modifier.testTag("settings_light_theme_switch")
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Animation d'introduction au démarrage", color = SilverCrisp)
                        Switch(
                            checked = settings.introAnimationEnabled,
                            onCheckedChange = onUpdateIntroAnim,
                            modifier = Modifier.testTag("settings_intro_anim_switch")
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "وضع الاقتصاد (إيقاف الخلفيات المتحركة)"
                                    AppLanguage.EN -> "Economy Mode (pause live animations)"
                                    AppLanguage.FR -> "Mode Économie (pause animations)"
                                },
                                color = SilverCrisp
                            )
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "موصى به لأجهزة TV والهواتف الاقتصادية"
                                    AppLanguage.EN -> "Recommended for low-RAM TV boxes & phones"
                                    AppLanguage.FR -> "Recommandé pour TV Box et téléphones légers"
                                },
                                color = SilverText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = settings.economyMode,
                            onCheckedChange = onUpdateEconomyMode,
                            modifier = Modifier.testTag("settings_economy_mode_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenHomeSettings,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.weight(1f).testTag("settings_default_launcher_btn")
                        ) {
                            Text(
                                text = when {
                                    isDefaultLauncher && settings.language == AppLanguage.AR -> "الشاشة الرئيسية ✓"
                                    isDefaultLauncher && settings.language == AppLanguage.EN -> "Default Home ✓"
                                    isDefaultLauncher -> "Launcher actif ✓"
                                    settings.language == AppLanguage.AR -> "تعيين كشاشة رئيسية"
                                    settings.language == AppLanguage.EN -> "Set as Home"
                                    else -> "Définir comme Accueil"
                                },
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = onOpenDiagnostics,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalSurfaceElevated, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("settings_open_diagnostics_btn")
                        ) {
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "التشخيص"
                                    AppLanguage.EN -> "Diagnostics"
                                    AppLanguage.FR -> "Diagnostic"
                                }
                            )
                        }
                    }

                    Text("Présentation (Auto / Tactile / Android TV)", color = SilverText, style = MaterialTheme.typography.bodyMedium)
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(InterfaceMode.entries) { mode ->
                            FilterChip(
                                selected = settings.interfaceMode == mode,
                                onClick = { onUpdateInterfaceMode(mode) },
                                label = { Text(mode.name) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_mode_${mode.name}")
                            )
                        }
                    }
                }
            }
        }

        // Wallpaper Library, Preview & Restore Original
        item {
            val currentThumb = resolveBackdropDrawable(settings.backdropStyle, "HOME")
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Wallpaper, contentDescription = null, tint = SkyBlueGlow)
                        Text("Fonds d'écran & Bibliothèque", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(RoyalGradients.MainBackdrop)
                            .border(1.dp, SilverBorder, RoundedCornerShape(20.dp))
                    ) {
                        if (currentThumb != null) {
                            Image(
                                painter = painterResource(id = currentThumb),
                                contentDescription = settings.backdropStyle.label(settings.language),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(modifier = Modifier.fillMaxSize().background(RoyalGradients.HeroOverlay))
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                            Text("Fond actif", style = MaterialTheme.typography.labelSmall, color = SilverText)
                            Text(settings.backdropStyle.label(settings.language), style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onOpenWallpaperLibrary,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.weight(1f).testTag("settings_open_wallpapers")
                        ) {
                            Icon(Icons.Default.Wallpaper, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Bibliothèque & Aperçu", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onResetOriginalBackdrop,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("settings_reset_wallpaper")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = SilverText)
                            Spacer(Modifier.width(4.dp))
                            Text("Origine", color = SilverCrisp)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rotation automatique des fonds (60 s)", color = SilverCrisp)
                        Switch(
                            checked = settings.autoRotateWallpaper,
                            onCheckedChange = onUpdateAutoRotateWallpaper,
                            modifier = Modifier.testTag("settings_autorotate_switch")
                        )
                    }
                }
            }
        }

        // Luxury Intro, Screensaver, Weather, Font Scale & Effects
        item {
            var cityDraft by remember(settings.weatherCity) { mutableStateOf(settings.weatherCity) }
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        when (settings.language) {
                            AppLanguage.AR -> "الهوية والمقدمة وشاشة التوقف"
                            AppLanguage.EN -> "Intro, Screensaver & Luxury UI"
                            AppLanguage.FR -> "Intro, Veille & Personnalisation"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = SilverCrisp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (settings.language) {
                                AppLanguage.AR -> "مدة المقدمة السينمائية: ${settings.introDurationSec}ث"
                                AppLanguage.EN -> "Intro duration: ${settings.introDurationSec}s"
                                AppLanguage.FR -> "Durée de l'intro : ${settings.introDurationSec}s"
                            },
                            color = SilverCrisp
                        )
                        TextButton(
                            onClick = onReplayIntro,
                            modifier = Modifier.testTag("settings_replay_intro_button")
                        ) {
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "إعادة عرض المقدمة"
                                    AppLanguage.EN -> "Replay Intro"
                                    AppLanguage.FR -> "Rejouer l'intro"
                                },
                                color = com.example.ui.theme.SoftGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(5, 8, 10, 12, 15)) { sec ->
                            FilterChip(
                                selected = settings.introDurationSec == sec,
                                onClick = { onUpdateIntroDurationSec(sec) },
                                label = { Text("${sec}s") },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_intro_sec_$sec")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (settings.language) {
                                AppLanguage.AR -> "شاشة التوقف الفاخرة (${settings.screensaverTimeoutMin} د)"
                                AppLanguage.EN -> "Luxury Screensaver (${settings.screensaverTimeoutMin}m)"
                                AppLanguage.FR -> "Écran de veille (${settings.screensaverTimeoutMin}m)"
                            },
                            color = SilverCrisp
                        )
                        Switch(
                            checked = settings.screensaverEnabled,
                            onCheckedChange = { onUpdateScreensaver(it, null) },
                            modifier = Modifier.testTag("settings_screensaver_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.focusGroup().weight(1f)
                        ) {
                            items(listOf(1, 2, 5, 10, 15)) { min ->
                                FilterChip(
                                    selected = settings.screensaverTimeoutMin == min,
                                    onClick = { onUpdateScreensaver(settings.screensaverEnabled, min) },
                                    label = { Text("${min}m") },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("settings_screensaver_min_$min")
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onPreviewScreensaver,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("settings_preview_screensaver_button")
                        ) {
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "معاينة"
                                    AppLanguage.EN -> "Preview"
                                    AppLanguage.FR -> "Aperçu"
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (settings.language) {
                                AppLanguage.AR -> "تقليل المؤثرات والحركة"
                                AppLanguage.EN -> "Reduce Visual Effects"
                                AppLanguage.FR -> "Réduire les animations"
                            },
                            color = SilverCrisp
                        )
                        Switch(
                            checked = settings.reduceEffects,
                            onCheckedChange = onUpdateReduceEffects,
                            modifier = Modifier.testTag("settings_reduce_effects_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (settings.language) {
                                AppLanguage.AR -> "اقتراحات محلية ذكية"
                                AppLanguage.EN -> "Local Smart Suggestions"
                                AppLanguage.FR -> "Suggestions locales intelligentes"
                            },
                            color = SilverCrisp
                        )
                        Switch(
                            checked = settings.smartSuggestionsEnabled,
                            onCheckedChange = onUpdateSmartSuggestions,
                            modifier = Modifier.testTag("settings_smart_suggestions_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (settings.language) {
                                AppLanguage.AR -> "تنبيه عند اكتشاف حلقات جديدة"
                                AppLanguage.EN -> "New Episode Alerts"
                                AppLanguage.FR -> "Alertes nouveaux épisodes"
                            },
                            color = SilverCrisp
                        )
                        Switch(
                            checked = settings.newEpisodeRemindersEnabled,
                            onCheckedChange = onUpdateNewEpisodeReminders,
                            modifier = Modifier.testTag("settings_episode_alerts_switch")
                        )
                    }
                    Text(
                        when (settings.language) {
                            AppLanguage.AR -> "حجم الخط: ${(settings.fontScaleFactor * 100).toInt()}%"
                            AppLanguage.EN -> "Font Scale: ${(settings.fontScaleFactor * 100).toInt()}%"
                            AppLanguage.FR -> "Taille du texte : ${(settings.fontScaleFactor * 100).toInt()}%"
                        },
                        color = SilverText
                    )
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0.9f to "90%", 1.0f to "100%", 1.1f to "110%", 1.2f to "120%")) { (scale, label) ->
                            FilterChip(
                                selected = kotlin.math.abs(settings.fontScaleFactor - scale) < 0.03f,
                                onClick = { onUpdateFontScale(scale) },
                                label = { Text(label) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = cityDraft,
                        onValueChange = { cityDraft = it },
                        singleLine = true,
                        label = {
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "المدينة للطقس (اختياري، يدوي)"
                                    AppLanguage.EN -> "Weather City (optional, manual)"
                                    AppLanguage.FR -> "Ville météo (manuel)"
                                }
                            )
                        },
                        trailingIcon = {
                            TextButton(
                                onClick = { onUpdateWeatherCity(cityDraft.trim()) },
                                modifier = Modifier.dpadKeyboardOnOk().testTag("settings_weather_save_btn")
                            ) {
                                Text(
                                    when (settings.language) {
                                        AppLanguage.AR -> "حفظ"
                                        AppLanguage.EN -> "Save"
                                        AppLanguage.FR -> "OK"
                                    },
                                    color = com.example.ui.theme.SoftGold
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_weather_city_input")
                    )
                }
            }
        }

        // Player, Audio, Subtitles & Video Quality
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.settingsPlayer, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)

                    Text("Qualité vidéo préférée", color = SilverText)
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoQualityPref.entries) { q ->
                            FilterChip(
                                selected = settings.videoQuality == q,
                                onClick = { onUpdateVideoQuality(q) },
                                label = { Text(q.name) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_quality_${q.name}")
                            )
                        }
                    }

                    Text("Piste audio préférée", color = SilverText)
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AudioLangPref.entries) { a ->
                            FilterChip(
                                selected = settings.audioLangPref == a,
                                onClick = { onUpdateAudioLang(a) },
                                label = { Text(a.label(settings.language)) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_audio_${a.name}")
                            )
                        }
                    }

                    Text("Sous-titres par défaut", color = SilverText)
                    LazyRow(
            modifier = Modifier.focusGroup(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SubtitleLangPref.entries) { s ->
                            FilterChip(
                                selected = settings.subtitleLangPref == s,
                                onClick = { onUpdateSubtitleLang(s) },
                                label = { Text(s.label(settings.language)) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_sub_${s.name}")
                            )
                        }
                    }

                    Text("Lecteur par défaut", color = SilverText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerEnginePref.entries.forEach { eng ->
                            FilterChip(
                                selected = settings.playerEngine == eng,
                                onClick = { onUpdatePlayerEngine(eng) },
                                label = { Text(eng.name) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_engine_${eng.name}")
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifications", color = SilverCrisp)
                        Switch(
                            checked = settings.notificationsEnabled,
                            onCheckedChange = onUpdateNotifications,
                            modifier = Modifier.testTag("settings_notifications_switch")
                        )
                    }
                }
            }
        }

        // Network, Storage & Cache
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Réseau, Stockage & Cache", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)

                    Text("Délai réseau HTTP (${settings.networkTimeoutSec} s)", color = SilverText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 25, 40).forEach { sec ->
                            FilterChip(
                                selected = settings.networkTimeoutSec == sec,
                                onClick = { onUpdateNetworkTimeout(sec) },
                                label = { Text("${sec}s") },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("settings_timeout_$sec")
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Reconnexion auto en cas de coupure", color = SilverCrisp)
                        Switch(
                            checked = settings.autoReconnectStream,
                            onCheckedChange = onUpdateAutoReconnect,
                            modifier = Modifier.testTag("settings_autoreconnect_switch")
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Autoriser lecture sur réseau mobile (4G/5G)", color = SilverCrisp)
                        Switch(
                            checked = settings.allowMeteredPlayback,
                            onCheckedChange = onUpdateAllowMetered,
                            modifier = Modifier.testTag("settings_metered_switch")
                        )
                    }

                    Text(
                        "Stockage local : $totalCatalogItems élément(s) indexé(s) • Cache disque : ${diagnostics.cacheSizeKb} Ko",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                    OutlinedButton(
                        onClick = onClearCache,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().testTag("settings_clear_cache_button")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, tint = SilverText)
                        Spacer(Modifier.width(6.dp))
                        Text("Vider le cache média et catalogue", color = SilverCrisp)
                    }
                }
            }
        }

        // Parental Control & Security
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = SkyBlueGlow)
                        Text(strings.settingsSecurity, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Bloquer les contenus adultes (+18)", color = SilverCrisp)
                        Switch(
                            enabled = !isSensitiveLocked,
                            checked = settings.blockAdultContent,
                            onCheckedChange = onUpdateBlockAdult,
                            modifier = Modifier.testTag("settings_block_adult_switch")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Protéger les paramètres sensibles par PIN", color = SilverCrisp)
                        Switch(
                            enabled = settings.parentalPinConfigured && !isSensitiveLocked,
                            checked = settings.protectSensitiveSettings,
                            onCheckedChange = onUpdateProtectSensitive,
                            modifier = Modifier.testTag("settings_protect_pin_switch")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            enabled = !isSensitiveLocked,
                            onClick = { showCreatePinDialog = true },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.weight(1f).testTag("settings_pin_button")
                        ) {
                            Text(if (settings.parentalPinConfigured) strings.changePin else strings.createPin)
                        }
                        if (settings.parentalPinConfigured && parentalUnlocked) {
                            OutlinedButton(onClick = onLockParental, shape = RoundedCornerShape(50)) {
                                Text("Verrouiller", color = SilverCrisp)
                            }
                            OutlinedButton(onClick = onRemovePin, shape = RoundedCornerShape(50)) {
                                Text("Effacer PIN", color = SkyBlueGlow)
                            }
                        }
                    }
                }
            }
        }

        // Backup & Restore (Encrypted)
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.settingsBackup, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    Text(
                        "Les mots de passe et identifiants sont protégés par chiffrement AES-256-GCM (jamais en clair).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            enabled = !isSensitiveLocked,
                            onClick = { showBackupExportDialog = true },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Exporter", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            enabled = !isSensitiveLocked,
                            onClick = { openDocLauncher.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, tint = SilverText)
                            Spacer(Modifier.width(6.dp))
                            Text("Restaurer", color = SilverCrisp)
                        }
                    }
                    if (onExportLauncherConfigJson != null && onImportLauncherConfigJson != null) {
                        Text(
                            when (settings.language) {
                                AppLanguage.AR -> "نسخة إعدادات المشغّل فقط (بدون كلمات مرور أو اشتراكات)"
                                AppLanguage.EN -> "Launcher layout config only (no passwords/secrets)"
                                AppLanguage.FR -> "Config du launcher uniquement (sans mots de passe)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { exportLauncherJsonLauncher.launch("rokhou_launcher_config.json") },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f).testTag("settings_export_launcher_json_btn")
                            ) {
                                Text("تصدير JSON", color = SilverCrisp)
                            }
                            OutlinedButton(
                                onClick = { importLauncherJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f).testTag("settings_import_launcher_json_btn")
                            ) {
                                Text("استيراد JSON", color = SilverCrisp)
                            }
                        }
                    }
                    if (onResetSafeSettings != null) {
                        TextButton(
                            enabled = !isSensitiveLocked,
                            onClick = onResetSafeSettings,
                            modifier = Modifier.testTag("settings_reset_safe_btn")
                        ) {
                            Text(
                                when (settings.language) {
                                    AppLanguage.AR -> "استعادة الإعدادات الافتراضية (مع حفظ الاشتراكات)"
                                    AppLanguage.EN -> "Reset UI Defaults (Keep Subscriptions)"
                                    AppLanguage.FR -> "Réinitialiser l'interface (garder abonnements)"
                                },
                                color = SkyBlueGlow
                            )
                        }
                    }
                }
            }
        }

        // App Updates
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = SkyBlueGlow)
                        Text(strings.settingsUpdates, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    }
                    Text("Version installée : ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})", color = SilverCrisp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Vérifier au démarrage", color = SilverCrisp)
                        Switch(checked = settings.autoCheckUpdates, onCheckedChange = onUpdateAutoUpdates)
                    }
                    OutlinedTextField(
                        value = manifestDraft,
                        onValueChange = { manifestDraft = it },
                        label = { Text("URL Manifeste HTTPS officiel de mise à jour") },
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true,
                        modifier = Modifier.dpadKeyboardOnOk()
                            .fillMaxWidth()
                            .testTag("settings_update_manifest_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onUpdateManifestUrl(manifestDraft)
                                if (onCheckUpdatesWithUrl != null) {
                                    onCheckUpdatesWithUrl(manifestDraft)
                                } else {
                                    onCheckUpdates()
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("settings_check_updates_btn")
                        ) {
                            Text(strings.checkUpdates)
                        }
                    }
                    when (updateResult) {
                        UpdateCheckResult.UpToDate -> Text(strings.upToDate, color = StatusEmerald)
                        is UpdateCheckResult.Error -> Text(updateResult.message, color = SkyBlueGlow)
                        is UpdateCheckResult.Available -> {
                            Text(
                                "${strings.updateAvailable} : ${BuildConfig.VERSION_NAME} → ${updateResult.info.versionName} (code ${updateResult.info.versionCode})",
                                color = SilverCrisp,
                                fontWeight = FontWeight.Bold
                            )
                            if (updateResult.info.releaseNotes.isNotBlank()) {
                                Text(updateResult.info.releaseNotes, color = SilverText)
                            }
                            if (updateInstallState.isDownloading) {
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { updateInstallState.progressPercent / 100f },
                                    color = SkyBlueGlow,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "Téléchargement et vérification SHA-256... ${updateInstallState.progressPercent}%",
                                    color = SkyBlueGlow,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (updateInstallState.needsInstallPermission) {
                                Text(
                                    "Autorisation requise : activez l'installation depuis cette application dans les paramètres Android.",
                                    color = SkyBlueGlow,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            updateInstallState.errorMessage?.let { err ->
                                Text(err, color = androidx.compose.ui.graphics.Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                when {
                                    updateInstallState.needsInstallPermission && onOpenUnknownSourcesSettings != null -> {
                                        Button(
                                            onClick = onOpenUnknownSourcesSettings,
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                            modifier = Modifier.testTag("settings_update_permission_btn")
                                        ) {
                                            Text("Autoriser", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    updateInstallState.verifiedApk != null && onRetryLaunchVerifiedApk != null -> {
                                        Button(
                                            onClick = onRetryLaunchVerifiedApk,
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                            modifier = Modifier.testTag("settings_update_install_btn")
                                        ) {
                                            Text("Installer maintenant", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = {
                                                if (onDownloadAndInstallUpdate != null) {
                                                    onDownloadAndInstallUpdate(updateResult.info)
                                                } else {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateResult.info.downloadUrl))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    runCatching { context.startActivity(intent) }
                                                        .onFailure {
                                                            Toast.makeText(context, "Aucun navigateur compatible disponible", Toast.LENGTH_SHORT).show()
                                                        }
                                                }
                                            },
                                            enabled = !updateInstallState.isDownloading,
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                            modifier = Modifier.testTag("settings_update_download_btn")
                                        ) {
                                            Text("Mettre à jour maintenant", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onDeferUpdate(updateResult.info.versionCode) },
                                    enabled = !updateInstallState.isDownloading,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("settings_update_later_btn")
                                ) {
                                    Text("Plus tard", color = SilverCrisp)
                                }
                            }
                        }
                        UpdateCheckResult.NotConfigured -> {
                            Text(
                                "Configurez une URL manifeste HTTPS officielle. L'APK téléchargé est vérifié (SHA-256 + signature) puis installé avec confirmation Android.",
                                color = SilverMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Shortcuts & Admin
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.settingsSystem, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenSubscriptions, enabled = !isSensitiveLocked, shape = RoundedCornerShape(50), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Subscriptions, contentDescription = null, tint = SilverText)
                            Spacer(Modifier.width(4.dp))
                            Text("Abonnements", color = SilverCrisp)
                        }
                        OutlinedButton(onClick = onOpenQrTransfer, shape = RoundedCornerShape(50), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, tint = SilverText)
                            Spacer(Modifier.width(4.dp))
                            Text("QR Code", color = SilverCrisp)
                        }
                    }
                    OutlinedButton(onClick = onOpenSupport, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = SilverText)
                        Spacer(Modifier.width(6.dp))
                        Text("Assistance & Diagnostic", color = SilverCrisp)
                    }
                    Button(
                        onClick = onOpenAdmin,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_admin")
                    ) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.adminSpaceTitle)
                    }
                }
            }
        }
    }

    if (showCreatePinDialog) {
        ParentalPinDialog(
            title = if (settings.parentalPinConfigured) strings.changePin else strings.createPin,
            isCreateMode = true,
            errorMessage = null,
            onConfirmPin = { pin ->
                scope.launch {
                    onSetPin(pin)
                    showCreatePinDialog = false
                }
            },
            onDismiss = { showCreatePinDialog = false }
        )
    }

    if (showUnlockDialog) {
        ParentalPinDialog(
            title = strings.parentalLockedTitle,
            isCreateMode = false,
            errorMessage = pinError,
            onConfirmPin = { pin ->
                scope.launch {
                    if (onVerifyPin(pin)) {
                        pinError = null
                        showUnlockDialog = false
                    } else {
                        pinError = strings.wrongPin
                    }
                }
            },
            onDismiss = {
                pinError = null
                showUnlockDialog = false
            }
        )
    }

    if (showBackupExportDialog) {
        AlertDialog(
            onDismissRequest = { showBackupExportDialog = false },
            containerColor = RoyalCanvas,
            shape = RoundedCornerShape(26.dp),
            title = { Text(strings.exportBackup, color = SilverCrisp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Définissez une phrase secrète (6 caractères min.) pour chiffrer la sauvegarde.", color = SilverText)
                    OutlinedTextField(
                modifier = Modifier.dpadKeyboardOnOk(),
                        value = pendingBackupPass,
                        onValueChange = { pendingBackupPass = it },
                        label = { Text("Mot de passe de chiffrement") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeHistoryInBackup, onCheckedChange = { includeHistoryInBackup = it })
                        Text("Inclure l'historique de lecture", color = SilverCrisp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = pendingBackupPass.length >= 6,
                    onClick = {
                        showBackupExportDialog = false
                        createDocLauncher.launch("rokhou_backup.rokhoubackup")
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                ) { Text("Exporter") }
            },
            dismissButton = {
                TextButton(onClick = { showBackupExportDialog = false }) { Text(strings.cancel, color = SilverMuted) }
            }
        )
    }

    if (showBackupImportDialog && pendingRestoreUri != null) {
        var restorePass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupImportDialog = false },
            containerColor = RoyalCanvas,
            shape = RoundedCornerShape(26.dp),
            title = { Text("Confirmer la restauration", color = SilverCrisp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Attention : la restauration remplace vos abonnements et favoris actuels.", color = SilverText)
                    OutlinedTextField(
                modifier = Modifier.dpadKeyboardOnOk(),
                        value = restorePass,
                        onValueChange = { restorePass = it },
                        label = { Text("Mot de passe de la sauvegarde") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = restorePass.length >= 6,
                    onClick = {
                        val uri = pendingRestoreUri!!
                        showBackupImportDialog = false
                        pendingRestoreUri = null
                        onImportBackup(uri, restorePass)
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                ) { Text("Restaurer") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBackupImportDialog = false
                    pendingRestoreUri = null
                }) { Text(strings.cancel, color = SilverMuted) }
            }
        )
    }
}

@Composable
fun SupportScreen(
    diagnostics: DiagnosticsReport,
    logs: List<DiagnosticLogEntity>,
    onRunDiagnostics: () -> Unit,
    onClearCache: () -> Unit,
    onClearLogs: () -> Unit = {}
) {
    val strings = LocalStrings.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.SUPPORT,
                title = strings.menuSupport,
                subtitle = "Télémétrie temps réel, sonde réseau & journaux"
            )
        }

        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("État système & télémétrie réelle", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    Text("Réseau : ${if (diagnostics.isOnline) "En ligne" else "Hors ligne"} (${diagnostics.transportLabel})", color = SilverText)
                    Text("Sonde serveur : ${diagnostics.httpProbeStatus}", color = SkyBlueGlow)
                    Text("Cache disque : ${diagnostics.cacheSizeKb} Ko • RAM JVM : ${diagnostics.memoryUsedMb}/${diagnostics.memoryMaxMb} Mo", color = SilverText)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRunDiagnostics,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("support_run_diagnostics")
                        ) {
                            Text(strings.runDiagnostics, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onClearCache, shape = RoundedCornerShape(50)) {
                            Text("Vider cache", color = SilverCrisp)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader("Plateformes & formats vérifiés")
            CompatiblePlatformsStrip()
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Journal de diagnostic (${logs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (logs.isNotEmpty()) {
                    TextButton(onClick = onClearLogs) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = SkyBlueGlow)
                        Spacer(Modifier.width(4.dp))
                        Text("Vider journal", color = SkyBlueGlow)
                    }
                }
            }
        }
        items(logs.take(40), key = { it.id }) { log ->
            RoyalGlassCard(contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("[${log.level}] ${log.source}", style = MaterialTheme.typography.labelSmall, color = SkyBlueGlow)
                    Text(log.message, style = MaterialTheme.typography.bodyMedium, color = SilverCrisp)
                }
            }
        }
    }
}

@Composable
fun AdminScreen(
    initialAdminUrl: String,
    snapshot: AdminDashboardSnapshot?,
    onConnect: (String, String) -> Unit
) {
    val strings = LocalStrings.current
    var adminUrl by remember(initialAdminUrl) { mutableStateOf(initialAdminUrl) }
    var bearerToken by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.ADMIN,
                title = strings.adminSpaceTitle,
                subtitle = "Authentification HTTPS Bearer sans mot de passe intégré"
            )
        }
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.adminSecurityNotice, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                    OutlinedTextField(
                        value = adminUrl,
                        onValueChange = { adminUrl = it },
                        label = { Text("Endpoint API Admin (https://...)") },
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true,
                        modifier = Modifier.dpadKeyboardOnOk().fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bearerToken,
                        onValueChange = { bearerToken = it },
                        label = { Text("Jeton d'accès Bearer") },
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true,
                        modifier = Modifier.dpadKeyboardOnOk().fillMaxWidth()
                    )
                    Button(
                        onClick = { onConnect(adminUrl, bearerToken) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Authentifier la session Admin")
                    }
                }
            }
        }

        if (snapshot != null && snapshot.connected) {
            item {
                RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Vue d'ensemble serveur", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        Text("Utilisateurs : ${snapshot.totalUsers}", color = SilverText)
                        Text("Licences actives : ${snapshot.activeLicenses}", color = SilverText)
                        Text("Paiements confirmés : ${snapshot.confirmedPaymentsCount}", color = SilverText)
                        Text("Dernière version publiée : ${snapshot.latestAppVersion}", color = SilverText)
                        Text("Tickets support ouverts : ${snapshot.openSupportTickets}", color = SilverMuted)
                    }
                }
            }
        }
    }
}
