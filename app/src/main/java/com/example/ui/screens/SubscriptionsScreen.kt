package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.iptv.ConnectionTestReport
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.extractXtreamCredentialsFromUrl
import com.example.data.iptv.redactSensitiveCredentials
import com.example.data.iptv.sanitizeIptvCredential
import com.example.data.local.SubscriptionEntity
import com.example.data.iptv.detectSubscriptionText
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.i18n.LocalStrings
import com.example.security.CredentialVault
import com.example.ui.components.CompatiblePlatform
import com.example.ui.components.CompatiblePlatformsStrip
import com.example.ui.components.PlatformVectorEmblem
import com.example.ui.components.RokhouIconColors
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.orbitingGoldenFocusGlow
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SubscriptionsScreen(
    subscriptions: List<SubscriptionEntity>,
    syncProgress: SyncProgress,
    isSensitiveLocked: Boolean = false,
    onRequestUnlock: () -> Unit = {},
    onTestConnection: suspend (SubscriptionType, String, String, String, String) -> ConnectionTestReport,
    onSaveSubscription: (
        existingId: Long,
        name: String,
        type: SubscriptionType,
        serverUrl: String,
        username: String,
        password: String,
        macAddress: String,
        extraParams: String,
        setDefault: Boolean
    ) -> Unit,
    onImportM3uFile: (String, Uri) -> Unit,
    onVerifySample: (Long) -> Unit,
    onSyncFull: (Long) -> Unit,
    onToggleActive: (SubscriptionEntity) -> Unit,
    onSetDefault: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenQrTransfer: () -> Unit,
    onOpenSmartDoctor: (Long) -> Unit = {},
    onActivateOnly: (Long) -> Unit = {},
    onSaveWithoutTest: ((
        existingId: Long,
        name: String,
        type: SubscriptionType,
        serverUrl: String,
        username: String,
        password: String,
        macAddress: String,
        extraParams: String,
        setDefault: Boolean
    ) -> Unit)? = null,
    onCancelSync: (Long) -> Unit = {},
    onUpdateSections: (subId: Long, showLive: Boolean, showMovies: Boolean, showSeries: Boolean) -> Unit = { _, _, _, _ -> },
    onSaveSubscriptionWithSections: ((
        existingId: Long,
        name: String,
        type: SubscriptionType,
        serverUrl: String,
        username: String,
        password: String,
        macAddress: String,
        extraParams: String,
        setDefault: Boolean,
        showLive: Boolean,
        showMovies: Boolean,
        showSeries: Boolean,
        verifyAndSync: Boolean
    ) -> Unit)? = null
) {
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var showFormSheet by remember { mutableStateOf(false) }
    var editingSub by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var prefillPasteUrl by remember { mutableStateOf<String?>(null) }
    var pendingDeleteSub by remember { mutableStateOf<SubscriptionEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val syncDateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    val m3uFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onImportM3uFile("Playlist M3U", uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.SUBSCRIPTIONS,
                title = strings.menuSubscriptions,
                subtitle = "${subscriptions.size} abonnement(s) • Xtream, M3U/M3U8 & Stalker"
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
                        Text(
                            "Modification protégée par code PIN parental.",
                            color = SilverCrisp,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onRequestUnlock,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.unlock)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompatiblePlatformsStrip(modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    var pasteFocused by remember { mutableStateOf(false) }
                    OutlinedButton(
                        enabled = !isSensitiveLocked,
                        onClick = {
                            val clip = sanitizeIptvCredential(clipboard.getText()?.text.orEmpty())
                            editingSub = null
                            prefillPasteUrl = clip
                            showFormSheet = true
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .onFocusChanged { pasteFocused = it.isFocused }
                            .orbitingGoldenFocusGlow(pasteFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                            .testTag("paste_subscription_button")
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp), tint = RokhouIconColors.tint(pasteFocused, false))
                        Spacer(Modifier.width(4.dp))
                        Text("لصق", color = SilverCrisp)
                    }
                    var qrFocused by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = onOpenQrTransfer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .onFocusChanged { qrFocused = it.isFocused }
                            .orbitingGoldenFocusGlow(qrFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                            .testTag("sub_open_qr_button")
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = RokhouIconColors.tint(qrFocused, false))
                        Spacer(Modifier.width(4.dp))
                        Text("QR", color = SilverCrisp)
                    }
                    var addFocused by remember { mutableStateOf(false) }
                    Button(
                        enabled = !isSensitiveLocked,
                        onClick = {
                            editingSub = null
                            prefillPasteUrl = null
                            showFormSheet = true
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier
                            .onFocusChanged { addFocused = it.isFocused }
                            .orbitingGoldenFocusGlow(addFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                            .testTag("add_subscription_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = RokhouIconColors.tint(addFocused, true))
                        Spacer(Modifier.width(4.dp))
                        Text("Ajouter")
                    }
                }
            }
        }

        if (syncProgress.isSyncing) {
            item {
                RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = syncProgress.stageMessage,
                                style = MaterialTheme.typography.titleMedium,
                                color = SilverCrisp,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { onCancelSync(syncProgress.subscriptionId) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("cancel_sync_button")
                            ) {
                                Text("Annuler", color = SilverCrisp)
                            }
                        }
                        if (syncProgress.channelsLoaded > 0 || syncProgress.moviesLoaded > 0 || syncProgress.seriesLoaded > 0 || syncProgress.elapsedMs > 0L) {
                            val elapsedSec = syncProgress.elapsedMs / 1000L
                            Text(
                                text = buildString {
                                    append("Live: ${syncProgress.channelsLoaded}")
                                    append(" • Films: ${syncProgress.moviesLoaded}")
                                    append(" • Séries: ${syncProgress.seriesLoaded}")
                                    if (elapsedSec > 0L) append(" • ${elapsedSec}s")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                        if (syncProgress.progressFraction > 0f && syncProgress.progressFraction < 1f) {
                            LinearProgressIndicator(
                                progress = { syncProgress.progressFraction.coerceIn(0f, 1f) },
                                color = SkyBlueGlow,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(
                                color = SkyBlueGlow,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        if (subscriptions.isEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.emptyHomeTitle, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        Text(strings.emptyHomeSubtitle, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    editingSub = null
                                    showFormSheet = true
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                            ) {
                                Text(strings.addSubscription, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { m3uFilePicker.launch(arrayOf("*/*")) }, shape = RoundedCornerShape(50)) {
                                Icon(Icons.Default.FileOpen, contentDescription = null, tint = SilverText)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.importFile, color = SilverCrisp)
                            }
                        }
                    }
                }
            }
        }

        items(subscriptions, key = { it.id }) { sub ->
            val expiryState = com.example.data.local.ExpiryStatus.fromStringOrDefault(sub.expiryStatus)
            val isErrorStatus = sub.status in setOf(
                SubscriptionStatus.AUTH_FAILED.name,
                SubscriptionStatus.UNREACHABLE.name,
                SubscriptionStatus.NETWORK_ERROR.name,
                SubscriptionStatus.ERROR.name
            )
            val connectionLabel = when (sub.status) {
                SubscriptionStatus.ACTIVE.name -> "Connecté (${strings.active})"
                SubscriptionStatus.CONNECTED.name -> "Connecté"
                SubscriptionStatus.EXPIRED.name -> "Connecté (validité expirée)"
                SubscriptionStatus.EMPTY_CATALOG.name -> "Connecté (catalogue vide)"
                SubscriptionStatus.DISABLED.name -> strings.disabled
                SubscriptionStatus.AUTH_FAILED.name -> "Identifiants refusés"
                SubscriptionStatus.UNREACHABLE.name -> "Serveur injoignable"
                SubscriptionStatus.NETWORK_ERROR.name -> "Erreur réseau / HTTP"
                SubscriptionStatus.PARTIAL.name -> "Chargement partiel"
                SubscriptionStatus.ERROR.name -> "Erreur connexion"
                else -> if (sub.lastConnectedAt > 0L) "Connecté" else "Enregistré (non testé)"
            }
            val statusColor = when (sub.status) {
                SubscriptionStatus.ACTIVE.name,
                SubscriptionStatus.CONNECTED.name -> StatusEmerald
                SubscriptionStatus.UNKNOWN_EXPIRY.name -> if (sub.lastConnectedAt > 0L) StatusEmerald else SubtleGold
                SubscriptionStatus.EXPIRED.name,
                SubscriptionStatus.PARTIAL.name,
                SubscriptionStatus.EMPTY_CATALOG.name -> SubtleGold
                SubscriptionStatus.AUTH_FAILED.name,
                SubscriptionStatus.UNREACHABLE.name,
                SubscriptionStatus.NETWORK_ERROR.name,
                SubscriptionStatus.ERROR.name -> StatusAlert
                else -> SilverText
            }
            val expiryText = when {
                expiryState == com.example.data.local.ExpiryStatus.EXPIRED &&
                    sub.expiryEpochSeconds != null && sub.expiryEpochSeconds > 0L ->
                    "Validité : expiré le ${dateFmt.format(Date(sub.expiryEpochSeconds * 1000L))} (non bloquant)"
                expiryState == com.example.data.local.ExpiryStatus.REJECTED ->
                    "Accès refusé par le serveur"
                sub.expiryEpochSeconds != null && sub.expiryEpochSeconds > 0L ->
                    "Validité : expire le ${dateFmt.format(Date(sub.expiryEpochSeconds * 1000L))}"
                isErrorStatus ->
                    "Validité : non vérifiée (connexion requise)"
                else ->
                    "Validité non précisée"
            }
            val lastSyncText = if (sub.lastSyncAt > 0L) {
                " • Synchro ${syncDateFmt.format(Date(sub.lastSyncAt))}"
            } else ""

            RoyalGlassCard(
                highlightAccent = sub.isDefault,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subscription_card_${sub.id}")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlatformVectorEmblem(
                                    platform = CompatiblePlatform.fromSubscriptionType(sub.type),
                                    size = 30.dp
                                )
                                Surface(color = RoyalSurfaceElevated, shape = RoundedCornerShape(50)) {
                                    Text(
                                        sub.type,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverCrisp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(color = StatusEmerald.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
                                    Text(
                                        "Enregistré",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusEmerald,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(sub.name, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                            }
                            val sourceHint = remember(sub.serverUrl, sub.type) {
                                val parsed = runCatching { Uri.parse(sub.serverUrl) }.getOrNull()
                                val scheme = parsed?.scheme?.lowercase(Locale.ROOT).orEmpty()
                                val host = parsed?.host.orEmpty()
                                when {
                                    scheme == "content" || scheme == "file" -> "Fichier local M3U"
                                    host.isNotBlank() -> {
                                        val portPart = parsed?.port?.takeIf { it > 0 }?.let { ":$it" }.orEmpty()
                                        "$host$portPart"
                                    }
                                    else -> redactSensitiveCredentials(sub.serverUrl).take(64)
                                }
                            }
                            Text(
                                text = "Connexion : $connectionLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor
                            )
                            Text(
                                text = if (sourceHint.isNotBlank()) "$expiryText • $sourceHint" else expiryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText,
                                maxLines = 1
                            )
                            Text(
                                "Catalogue : ${sub.channelsCount} chaînes • ${sub.moviesCount} films • ${sub.seriesCount} séries$lastSyncText",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverText
                            )
                            if (sub.lastError.isNotBlank()) {
                                Surface(
                                    color = RoyalPurple.copy(alpha = 0.24f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp)
                                        .testTag("subscription_error_${sub.id}")
                                ) {
                                    Text(
                                        sub.lastError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusAlert,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Switch(
                            checked = sub.isActive,
                            onCheckedChange = { onToggleActive(sub) },
                            colors = SwitchDefaults.colors(checkedThumbColor = SilverCrisp, checkedTrackColor = SkyBlueGlow)
                        )
                    }

                    // Independent non-exclusive sections: toggling hides/shows without deleting cached data.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubscriptionSectionToggleChip(
                            label = "القنوات (${sub.channelsCount})",
                            icon = Icons.Default.LiveTv,
                            enabled = sub.showLive,
                            tag = "sub_toggle_live_${sub.id}",
                            onToggle = {
                                onUpdateSections(sub.id, !sub.showLive, sub.showMovies, sub.showSeries)
                            }
                        )
                        SubscriptionSectionToggleChip(
                            label = "الأفلام (${sub.moviesCount})",
                            icon = Icons.Default.Movie,
                            enabled = sub.showMovies,
                            tag = "sub_toggle_movies_${sub.id}",
                            onToggle = {
                                onUpdateSections(sub.id, sub.showLive, !sub.showMovies, sub.showSeries)
                            }
                        )
                        SubscriptionSectionToggleChip(
                            label = "المسلسلات (${sub.seriesCount})",
                            icon = Icons.Default.Tv,
                            enabled = sub.showSeries,
                            tag = "sub_toggle_series_${sub.id}",
                            onToggle = {
                                onUpdateSections(sub.id, sub.showLive, sub.showMovies, !sub.showSeries)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        var verifyFocused by remember { mutableStateOf(false) }
                        OutlinedButton(
                            onClick = { onVerifySample(sub.id) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .onFocusChanged { verifyFocused = it.isFocused }
                                .orbitingGoldenFocusGlow(verifyFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = RokhouIconColors.tint(verifyFocused, false))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.verifySample, color = SilverCrisp)
                        }
                        var syncFocused by remember { mutableStateOf(false) }
                        Button(
                            onClick = { onSyncFull(sub.id) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier
                                .onFocusChanged { syncFocused = it.isFocused }
                                .orbitingGoldenFocusGlow(syncFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = RokhouIconColors.tint(syncFocused, false))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.syncFull, fontWeight = FontWeight.Bold)
                        }
                        if (subscriptions.size > 1 && (!sub.isActive || !sub.isDefault)) {
                            var actOnlyFocused by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { onActivateOnly(sub.id) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .onFocusChanged { actOnlyFocused = it.isFocused }
                                    .orbitingGoldenFocusGlow(actOnlyFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                                    .testTag("sub_activate_only_${sub.id}")
                            ) {
                                Text("Activer seul", color = SilverText)
                            }
                        }
                        var pasteSubFocused by remember { mutableStateOf(false) }
                        OutlinedButton(
                            enabled = !isSensitiveLocked,
                            onClick = {
                                val clip = sanitizeIptvCredential(clipboard.getText()?.text.orEmpty())
                                editingSub = sub
                                prefillPasteUrl = clip
                                showFormSheet = true
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .onFocusChanged { pasteSubFocused = it.isFocused }
                                .orbitingGoldenFocusGlow(pasteSubFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                                .testTag("sub_paste_${sub.id}")
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "لصق", modifier = Modifier.size(16.dp), tint = RokhouIconColors.tint(pasteSubFocused, false))
                            Spacer(Modifier.width(4.dp))
                            Text("لصق", color = SilverCrisp)
                        }
                        var editFocused by remember { mutableStateOf(false) }
                        OutlinedButton(
                            enabled = !isSensitiveLocked,
                            onClick = {
                                editingSub = sub
                                prefillPasteUrl = null
                                showFormSheet = true
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .onFocusChanged { editFocused = it.isFocused }
                                .orbitingGoldenFocusGlow(editFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                                .testTag("sub_edit_${sub.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "تعديل", modifier = Modifier.size(16.dp), tint = RokhouIconColors.tint(editFocused, false))
                            Spacer(Modifier.width(4.dp))
                            Text("تعديل", color = SilverCrisp)
                        }
                        var delFocused by remember { mutableStateOf(false) }
                        OutlinedButton(
                            enabled = !isSensitiveLocked,
                            onClick = { pendingDeleteSub = sub },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .onFocusChanged { delFocused = it.isFocused }
                                .orbitingGoldenFocusGlow(delFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                                .testTag("sub_delete_${sub.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "مسح", modifier = Modifier.size(16.dp), tint = if (delFocused) RokhouIconColors.Focused else StatusAlert)
                            Spacer(Modifier.width(4.dp))
                            Text("مسح", color = StatusAlert)
                        }
                        var docFocused by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = { onOpenSmartDoctor(sub.id) },
                            modifier = Modifier
                                .onFocusChanged { docFocused = it.isFocused }
                                .orbitingGoldenFocusGlow(docFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                                .testTag("sub_doctor_${sub.id}")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "طبيب الاشتراكات الذكي", tint = RokhouIconColors.tint(docFocused, false))
                        }
                        var starFocused by remember { mutableStateOf(false) }
                        IconButton(
                            enabled = !isSensitiveLocked,
                            onClick = { onSetDefault(sub.id) },
                            modifier = Modifier
                                .onFocusChanged { starFocused = it.isFocused }
                                .orbitingGoldenFocusGlow(starFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                        ) {
                            Icon(
                                if (sub.isDefault) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = strings.setAsDefault,
                                tint = RokhouIconColors.tint(starFocused, sub.isDefault)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        SubscriptionEditorSheet(
            initial = editingSub,
            prefillServerUrl = prefillPasteUrl,
            onTestConnection = onTestConnection,
            onImportM3uFile = { name, uri ->
                showFormSheet = false
                prefillPasteUrl = null
                onImportM3uFile(name, uri)
            },
            onSave = { id, name, type, url, user, pass, mac, extra, isDef, sLive, sMovies, sSeries ->
                showFormSheet = false
                prefillPasteUrl = null
                if (onSaveSubscriptionWithSections != null) {
                    onSaveSubscriptionWithSections(id, name, type, url, user, pass, mac, extra, isDef, sLive, sMovies, sSeries, true)
                } else {
                    onSaveSubscription(id, name, type, url, user, pass, mac, extra, isDef)
                }
            },
            onSaveWithoutTest = if (onSaveSubscriptionWithSections != null || onSaveWithoutTest != null) {
                { id, name, type, url, user, pass, mac, extra, isDef, sLive, sMovies, sSeries ->
                    showFormSheet = false
                    prefillPasteUrl = null
                    if (onSaveSubscriptionWithSections != null) {
                        onSaveSubscriptionWithSections(id, name, type, url, user, pass, mac, extra, isDef, sLive, sMovies, sSeries, false)
                    } else {
                        onSaveWithoutTest?.invoke(id, name, type, url, user, pass, mac, extra, isDef)
                    }
                }
            } else null,
            onDismiss = {
                showFormSheet = false
                prefillPasteUrl = null
            }
        )
    }

    pendingDeleteSub?.let { sub ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSub = null },
            containerColor = RoyalCanvas,
            shape = RoundedCornerShape(26.dp),
            title = { Text(strings.confirmDeleteTitle, color = SilverCrisp) },
            text = { Text("Supprimer l'abonnement « ${sub.name} » et son cache local ?", color = SilverText) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(sub.id)
                        pendingDeleteSub = null
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple, contentColor = SilverCrisp)
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSub = null }) { Text(strings.cancel, color = SilverMuted) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionEditorSheet(
    initial: SubscriptionEntity?,
    prefillServerUrl: String? = null,
    onTestConnection: suspend (SubscriptionType, String, String, String, String) -> ConnectionTestReport,
    onImportM3uFile: (String, Uri) -> Unit,
    onSave: (Long, String, SubscriptionType, String, String, String, String, String, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onSaveWithoutTest: ((Long, String, SubscriptionType, String, String, String, String, String, Boolean, Boolean, Boolean, Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    fun detectTypeFromUrl(raw: String): SubscriptionType? {
        val lower = raw.lowercase()
        if (raw.isBlank()) return null
        return when {
            extractXtreamCredentialsFromUrl(raw) != null || lower.contains("player_api.php") -> SubscriptionType.XTREAM
            lower.contains("stalker_portal") || lower.contains("/portal.php") || lower.contains("load.php") || lower.contains("/c/") -> SubscriptionType.STALKER
            lower.contains(".m3u8") || lower.contains("output=m3u8") || lower.contains("output=hls") -> SubscriptionType.M3U8
            lower.contains(".m3u") || lower.contains("type=m3u") -> SubscriptionType.M3U
            else -> null
        }
    }

    val initialUrl = sanitizeIptvCredential(prefillServerUrl?.takeIf { it.isNotBlank() } ?: (initial?.serverUrl ?: ""))
    val detectedInitial = remember(initialUrl) {
        if (initial == null) detectSubscriptionText(initialUrl) else null
    }
    val detectedInitialType = remember(initialUrl) {
        if (initial == null) detectedInitial?.type ?: detectTypeFromUrl(initialUrl) else null
    }
    var selectedType by remember {
        mutableStateOf(
            enumValues<SubscriptionType>().firstOrNull { it.name == initial?.type }
                ?: detectedInitialType
                ?: SubscriptionType.XTREAM
        )
    }
    var name by remember { mutableStateOf(initial?.name?.ifBlank { detectedInitial?.name.orEmpty() } ?: detectedInitial?.name.orEmpty()) }
    val extractedInitial = remember(initialUrl) { extractXtreamCredentialsFromUrl(initialUrl) }
    var serverUrl by remember { mutableStateOf(detectedInitial?.serverUrl?.takeIf { it.isNotBlank() } ?: initialUrl) }
    var username by remember {
        mutableStateOf(
            initial?.username?.takeIf { it.isNotBlank() }
                ?: detectedInitial?.username?.takeIf { it.isNotBlank() }
                ?: extractedInitial?.first.orEmpty()
        )
    }
    var password by remember {
        mutableStateOf(
            initial?.encryptedPassword?.let { CredentialVault.decrypt(it) }?.takeIf { it.isNotBlank() }
                ?: detectedInitial?.password?.takeIf { it.isNotBlank() }
                ?: extractedInitial?.second.orEmpty()
        )
    }
    var macAddress by remember { mutableStateOf(initial?.macAddress?.takeIf { it.isNotBlank() } ?: detectedInitial?.macAddress.orEmpty()) }
    var smartFeedback by remember { mutableStateOf<String?>(null) }
    var extraParams by remember { mutableStateOf(initial?.extraParamsJson ?: "") }
    var showPassword by remember { mutableStateOf(false) }
    var setDefault by remember { mutableStateOf(initial?.isDefault ?: true) }
    var showLive by remember { mutableStateOf(initial?.showLive ?: true) }
    var showMovies by remember { mutableStateOf(initial?.showMovies ?: true) }
    var showSeries by remember { mutableStateOf(initial?.showSeries ?: true) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    fun applyServerUrlInput(raw: String, autoDetect: Boolean = true) {
        val cleaned = sanitizeIptvCredential(raw)
        if (autoDetect && cleaned.length > 12) {
            val detected = detectSubscriptionText(cleaned)
            if (detected != null && detected.serverUrl.isNotBlank()) {
                serverUrl = detected.serverUrl
                selectedType = detected.type
                if (name.isBlank() && detected.name.isNotBlank()) name = detected.name
                if (detected.username.isNotBlank()) username = detected.username
                if (detected.password.isNotBlank()) password = detected.password
                if (detected.macAddress.isNotBlank()) macAddress = detected.macAddress
                smartFeedback = when (detected.type) {
                    SubscriptionType.XTREAM -> if (detected.complete) "Abonnement Xtream détecté : champs remplis automatiquement." else "Informations Xtream incomplètes : vérifiez l'utilisateur et le mot de passe."
                    SubscriptionType.STALKER -> if (detected.complete) "Portail Stalker détecté : adresse et MAC remplies." else "Portail Stalker détecté : ajoutez l'adresse MAC."
                    SubscriptionType.M3U8 -> "Playlist M3U8 détectée : champ rempli automatiquement."
                    else -> "Playlist M3U détectée : champ rempli automatiquement."
                }
                return
            }
        }
        serverUrl = cleaned
        if (initial == null) {
            detectTypeFromUrl(cleaned)?.let { selectedType = it }
        }
        extractXtreamCredentialsFromUrl(cleaned)?.let { (u, p) ->
            if (username.isBlank() && u.isNotBlank()) username = u
            if (password.isBlank() && p.isNotBlank()) password = p
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onImportM3uFile(name.ifBlank { "Playlist M3U" }, uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = RoyalCanvas,
        contentColor = SilverCrisp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (initial == null) strings.addSubscription else "Modifier l'abonnement",
                style = MaterialTheme.typography.titleLarge,
                color = SilverCrisp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubscriptionType.entries.forEach { t ->
                    FilterChip(
                        selected = selectedType == t,
                        onClick = { selectedType = t },
                        shape = RoundedCornerShape(50),
                        leadingIcon = {
                            PlatformVectorEmblem(
                                platform = CompatiblePlatform.fromSubscriptionType(t.name),
                                size = 18.dp
                            )
                        },
                        label = { Text(t.name) }
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom de l'abonnement") },
                shape = RoundedCornerShape(18.dp),
                singleLine = true,
                trailingIcon = if (name.isNotBlank()) {
                    {
                        IconButton(onClick = { name = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "مسح", tint = SilverMuted)
                        }
                    }
                } else null,
                modifier = Modifier.fillMaxWidth().testTag("sub_name_input")
            )

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { value ->
                    smartFeedback = null
                    applyServerUrlInput(value, autoDetect = value.length - serverUrl.length > 12 || value.contains('\n'))
                },
                label = {
                    Text(
                        when (selectedType) {
                            SubscriptionType.XTREAM -> "Adresse du serveur ou lien Xtream (get.php, player_api.php, xtream://)"
                            SubscriptionType.STALKER -> "Adresse du portail Stalker"
                            else -> "URL M3U / M3U8"
                        }
                    )
                },
                supportingText = smartFeedback?.let { { Text(it, color = SkyBlueGlow) } },
                shape = RoundedCornerShape(18.dp),
                singleLine = true,
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (serverUrl.isNotBlank()) {
                            IconButton(
                                onClick = { serverUrl = "" },
                                modifier = Modifier.testTag("sub_url_clear_btn")
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "مسح", tint = StatusAlert)
                            }
                        }
                        IconButton(
                            onClick = {
                                smartFeedback = null
                                applyServerUrlInput(clipboard.getText()?.text.orEmpty(), autoDetect = true)
                            },
                            modifier = Modifier.testTag("sub_url_paste_btn")
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "لصق", tint = SkyBlueGlow)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("sub_url_input")
            )

            if (selectedType == SubscriptionType.XTREAM) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Nom d'utilisateur") },
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (username.isNotBlank()) {
                                IconButton(onClick = { username = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "مسح", tint = StatusAlert)
                                }
                            }
                            IconButton(onClick = { username = sanitizeIptvCredential(clipboard.getText()?.text.orEmpty()) }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "لصق", tint = SkyBlueGlow)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("sub_user_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mot de passe") },
                    supportingText = if (initial != null) {
                        { Text("Laisser vide pour conserver le mot de passe enregistré.", color = SilverMuted) }
                    } else null,
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (password.isNotBlank()) {
                                IconButton(onClick = { password = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "مسح", tint = StatusAlert)
                                }
                            }
                            IconButton(onClick = { password = sanitizeIptvCredential(clipboard.getText()?.text.orEmpty()) }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "لصق", tint = SkyBlueGlow)
                            }
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Afficher/Masquer",
                                    tint = SilverText
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("sub_pass_input")
                )
            }

            if (selectedType == SubscriptionType.STALKER) {
                OutlinedTextField(
                    value = macAddress,
                    onValueChange = { macAddress = sanitizeIptvCredential(it) },
                    label = { Text("Adresse MAC (ex: 00:1A:79:XX:XX:XX)") },
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (macAddress.isNotBlank()) {
                                IconButton(onClick = { macAddress = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "مسح", tint = StatusAlert)
                                }
                            }
                            IconButton(onClick = { macAddress = sanitizeIptvCredential(clipboard.getText()?.text.orEmpty()) }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "لصق", tint = SkyBlueGlow)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = extraParams,
                    onValueChange = { extraParams = it },
                    label = { Text("Champs complémentaires (optionnel)") },
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedType == SubscriptionType.M3U || selectedType == SubscriptionType.M3U8) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, tint = SilverText)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.importFile, color = SilverCrisp)
                }
            }

            if (!testStatus.isNullOrBlank()) {
                Text(testStatus.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = SilverText)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.setAsDefault, color = SilverCrisp)
                Switch(
                    checked = setDefault,
                    onCheckedChange = { setDefault = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = SilverCrisp, checkedTrackColor = SkyBlueGlow)
                )
            }

            Text("الأقسام المفعّلة لهذا الاشتراك (مستقلة):", style = MaterialTheme.typography.labelLarge, color = SilverCrisp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubscriptionSectionToggleChip(
                    label = "القنوات (Live)",
                    icon = Icons.Default.LiveTv,
                    enabled = showLive,
                    tag = "editor_toggle_live",
                    onToggle = { showLive = !showLive }
                )
                SubscriptionSectionToggleChip(
                    label = "الأفلام (Movies)",
                    icon = Icons.Default.Movie,
                    enabled = showMovies,
                    tag = "editor_toggle_movies",
                    onToggle = { showMovies = !showMovies }
                )
                SubscriptionSectionToggleChip(
                    label = "المسلسلات (Series)",
                    icon = Icons.Default.Tv,
                    enabled = showSeries,
                    tag = "editor_toggle_series",
                    onToggle = { showSeries = !showSeries }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    enabled = !isTesting && serverUrl.isNotBlank(),
                    onClick = {
                        isTesting = true
                        val cleanUrl = sanitizeIptvCredential(serverUrl)
                        val cleanUser = sanitizeIptvCredential(username)
                        val cleanPass = sanitizeIptvCredential(password)
                        val cleanMac = sanitizeIptvCredential(macAddress)
                        scope.launch {
                            val res = onTestConnection(selectedType, cleanUrl, cleanUser, cleanPass, cleanMac)
                            testStatus = res.message
                            isTesting = false
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isTesting) "Test..." else strings.testConnection, color = SilverCrisp)
                }

                Button(
                    enabled = serverUrl.isNotBlank(),
                    onClick = {
                        onSave(
                            initial?.id ?: 0L,
                            name.trim(),
                            selectedType,
                            sanitizeIptvCredential(serverUrl),
                            sanitizeIptvCredential(username),
                            sanitizeIptvCredential(password),
                            sanitizeIptvCredential(macAddress),
                            extraParams.trim(),
                            setDefault,
                            showLive,
                            showMovies,
                            showSeries
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                    modifier = Modifier.weight(1f).testTag("sub_save_button")
                ) {
                    Text(strings.save, fontWeight = FontWeight.Bold)
                }
            }
            if (onSaveWithoutTest != null) {
                TextButton(
                    enabled = serverUrl.isNotBlank(),
                    onClick = {
                        onSaveWithoutTest(
                            initial?.id ?: 0L,
                            name.trim(),
                            selectedType,
                            sanitizeIptvCredential(serverUrl),
                            sanitizeIptvCredential(username),
                            sanitizeIptvCredential(password),
                            sanitizeIptvCredential(macAddress),
                            extraParams.trim(),
                            setDefault,
                            showLive,
                            showMovies,
                            showSeries
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("sub_save_without_test_button")
                ) {
                    Text("Enregistrer sans tester le serveur", color = SilverText)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
internal fun SubscriptionSectionToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    tag: String,
    onToggle: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val tint = RokhouIconColors.tint(focused = focused, selected = enabled)
    Surface(
        shape = RoundedCornerShape(50),
        color = if (enabled) RoyalSurfaceElevated.copy(alpha = 0.92f) else RoyalCanvas.copy(alpha = 0.52f),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .onFocusChanged { focused = it.isFocused }
            .orbitingGoldenFocusGlow(focused = focused, selected = enabled, cornerRadius = 24.dp, strokeWidth = 2.dp)
            .clickable(role = Role.Switch, onClick = onToggle)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) SubtleGold else SilverMuted,
                fontWeight = if (enabled) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
