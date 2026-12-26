package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionType
import com.example.data.services.InternetQrSessionState
import com.example.data.services.PendingInternetQrTransfer
import com.example.data.services.QrCodeGenerator
import com.example.data.services.QrSessionState
import com.example.data.services.QrTransferPayload
import com.example.i18n.LocalStrings
import com.example.security.CredentialVault
import com.example.ui.components.RokhouIconColors
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.orbitingGoldenFocusGlow
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun QrTransferScreen(
    sessionState: QrSessionState,
    savedSubscriptions: List<SubscriptionEntity> = emptyList(),
    onStartReceiver: () -> Unit,
    onStopReceiver: () -> Unit,
    onSendToTv: (String, QrTransferPayload) -> Unit,
    configuredRelayUrl: String = "",
    internetSessionState: InternetQrSessionState = InternetQrSessionState(),
    pendingInternetTransfer: PendingInternetQrTransfer? = null,
    onSaveRelayUrl: (String) -> Unit = {},
    onStartInternetRelay: (String?) -> Unit = {},
    onStopInternetRelay: () -> Unit = {},
    onConfirmInternetTransfer: () -> Unit = {},
    onRejectInternetTransfer: () -> Unit = {}
) {
    val strings = LocalStrings.current
    var activeTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            RubricIdentityBanner(
                spec = RubricVisualSpec.QR_TRANSFER,
                title = strings.qrTransferTitle,
                subtitle = "Partage Wi-Fi LAN & Relais HTTPS Internet sécurisé"
            )
        }
        TabRow(selectedTabIndex = activeTab, containerColor = RoyalCanvas, contentColor = SkyBlueGlow) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("Recevoir sur TV", color = if (activeTab == 0) SilverCrisp else SilverMuted) },
                modifier = Modifier.testTag("qr_tab_receive")
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("Envoyer depuis Téléphone", color = if (activeTab == 1) SilverCrisp else SilverMuted) },
                modifier = Modifier.testTag("qr_tab_send")
            )
        }

        if (activeTab == 0) {
            TvReceiverTab(
                sessionState = sessionState,
                onStartLan = onStartReceiver,
                onStopLan = onStopReceiver,
                configuredRelayUrl = configuredRelayUrl,
                internetSessionState = internetSessionState,
                pendingInternetTransfer = pendingInternetTransfer,
                onSaveRelayUrl = onSaveRelayUrl,
                onStartInternetRelay = onStartInternetRelay,
                onStopInternetRelay = onStopInternetRelay,
                onConfirmInternetTransfer = onConfirmInternetTransfer,
                onRejectInternetTransfer = onRejectInternetTransfer
            )
        } else {
            PhoneSenderTab(savedSubscriptions, onSendToTv)
        }
    }
}

@Composable
private fun TvReceiverTab(
    sessionState: QrSessionState,
    onStartLan: () -> Unit,
    onStopLan: () -> Unit,
    configuredRelayUrl: String,
    internetSessionState: InternetQrSessionState,
    pendingInternetTransfer: PendingInternetQrTransfer?,
    onSaveRelayUrl: (String) -> Unit,
    onStartInternetRelay: (String?) -> Unit,
    onStopInternetRelay: () -> Unit,
    onConfirmInternetTransfer: () -> Unit,
    onRejectInternetTransfer: () -> Unit
) {
    var useInternetRelay by remember {
        mutableStateOf(
            internetSessionState.isRunning ||
                pendingInternetTransfer != null ||
                configuredRelayUrl.isNotBlank()
        )
    }
    var relayDraft by remember(configuredRelayUrl) { mutableStateOf(configuredRelayUrl) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(internetSessionState.isRunning, internetSessionState.expiresAtMs) {
        while (internetSessionState.isRunning && System.currentTimeMillis() <= internetSessionState.expiresAtMs) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val lanQrBitmap = remember(sessionState.transferUrl) {
        if (sessionState.transferUrl.isNotBlank()) QrCodeGenerator.generate(sessionState.transferUrl, 520) else null
    }
    val internetQrBitmap = remember(internetSessionState.pairingUrl) {
        if (internetSessionState.pairingUrl.isNotBlank()) {
            QrCodeGenerator.generate(internetSessionState.pairingUrl, 520)
        } else {
            null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = !useInternetRelay,
                    onClick = { useInternetRelay = false },
                    leadingIcon = { Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Réseau Local (Wi-Fi LAN)") },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RoyalSurface.copy(alpha = 0.72f),
                        labelColor = SilverText,
                        selectedContainerColor = RoyalBluePrimary,
                        selectedLabelColor = SilverCrisp,
                        selectedLeadingIconColor = SilverCrisp
                    ),
                    modifier = Modifier.testTag("qr_mode_lan")
                )
                FilterChip(
                    selected = useInternetRelay,
                    onClick = { useInternetRelay = true },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Internet (Relais HTTPS)") },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = RoyalSurface.copy(alpha = 0.72f),
                        labelColor = SilverText,
                        selectedContainerColor = RoyalBluePrimary,
                        selectedLabelColor = SilverCrisp,
                        selectedLeadingIconColor = SubtleGold
                    ),
                    modifier = Modifier.testTag("qr_mode_internet")
                )
            }
        }

        if (!useInternetRelay) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Transfert QR Wi-Fi Local (Téléphone → TV)", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        Text(
                            "1. Démarrez la session sur la TV.\n2. Scannez ce QR Code avec votre téléphone sur le même Wi-Fi.\n3. Saisissez ou collez votre abonnement — seul l'ajout est autorisé.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )

                        val isLanTokenConsumed = sessionState.receivedSubscriptionName != null
                        if (lanQrBitmap != null && !isLanTokenConsumed) {
                            Image(
                                bitmap = lanQrBitmap.asImageBitmap(),
                                contentDescription = "QR Code Transfert LAN",
                                modifier = Modifier
                                    .size(230.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .border(1.5.dp, SubtleGold.copy(alpha = 0.75f), RoundedCornerShape(22.dp))
                            )
                            Text(sessionState.transferUrl, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        } else if (!isLanTokenConsumed) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, tint = SkyBlueGlow, modifier = Modifier.size(84.dp))
                        }

                        if (sessionState.receivedSubscriptionName != null) {
                            Surface(
                                color = StatusEmerald.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.border(1.dp, StatusEmerald.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusEmerald)
                                    Text(
                                        "Reçu : ${sessionState.receivedSubscriptionName} (jeton utilisé — générez un nouveau QR pour un autre ajout)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StatusEmerald,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (sessionState.statusMessage.isNotBlank()) {
                            Text(sessionState.statusMessage, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = onStartLan,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier.testTag("qr_lan_start_button")
                            ) {
                                Text(
                                    if (isLanTokenConsumed) "Générer un nouveau QR"
                                    else if (sessionState.isRunning) "Nouveau QR"
                                    else "Générer QR Code",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (sessionState.isRunning && !isLanTokenConsumed) {
                                OutlinedButton(
                                    onClick = onStopLan,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("qr_lan_stop_button")
                                ) {
                                    Text("Fermer la session", color = SilverCrisp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (pendingInternetTransfer != null) {
                item {
                    RoyalGlassCard(
                        highlightAccent = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("qr_internet_confirm_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = SubtleGold)
                                Text(
                                    "Confirmation TV requise — Ajout d'abonnement",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SilverCrisp
                                )
                            }
                            Text(
                                "Un téléphone distant propose d'ajouter l'abonnement ci-dessous (portée : ajout uniquement). Vérifiez les informations avant de valider.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText
                            )
                            Text("Nom : ${pendingInternetTransfer.payload.name}", color = SilverCrisp, fontWeight = FontWeight.SemiBold)
                            Text("Format : ${pendingInternetTransfer.payload.type.name}", color = SilverText)
                            Text("Serveur / URL : ${pendingInternetTransfer.payload.serverUrl}", color = SilverText)
                            if (pendingInternetTransfer.payload.username.isNotBlank()) {
                                Text("Utilisateur : ${pendingInternetTransfer.payload.username}", color = SilverText)
                            }
                            if (pendingInternetTransfer.payload.password.isNotBlank()) {
                                Text("Mot de passe : •••••••• (transmis de façon sécurisée)", color = SilverText)
                            }
                            if (pendingInternetTransfer.payload.macAddress.isNotBlank()) {
                                Text("MAC : ${pendingInternetTransfer.payload.macAddress}", color = SilverText)
                            }
                            if (pendingInternetTransfer.isEndToEndEncrypted) {
                                Text(
                                    "Chiffrement bout-en-bout AES-256-GCM vérifié",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusEmerald
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = onConfirmInternetTransfer,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("qr_internet_confirm_button")
                                ) {
                                    Text("Confirmer l'ajout", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onRejectInternetTransfer,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("qr_internet_reject_button")
                                ) {
                                    Text("Refuser", color = StatusAlert, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Transfert QR par Internet (Relais HTTPS)",
                            style = MaterialTheme.typography.titleLarge,
                            color = SilverCrisp
                        )
                        Text(
                            "Permet d'ajouter un abonnement depuis un téléphone sur 4G/5G ou un autre réseau.\n• Jeton temporaire à usage unique (5 min)\n• Autorisation stricte : ajout d'abonnement uniquement\n• Aucun accès aux paramètres, favoris ou historique\n• Validation obligatoire sur cette TV",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText
                        )

                        OutlinedTextField(
                            value = relayDraft,
                            onValueChange = { relayDraft = it },
                            label = { Text("URL du serveur relais HTTPS (ex: https://relais.domaine.com)") },
                            shape = RoundedCornerShape(18.dp),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_relay_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSaveRelayUrl(relayDraft) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("qr_relay_save_button")
                            ) {
                                Text("Enregistrer URL", color = SilverCrisp)
                            }
                            Button(
                                onClick = { onStartInternetRelay(relayDraft) },
                                enabled = !internetSessionState.isConnecting,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("qr_internet_start_button")
                            ) {
                                Text(
                                    if (internetSessionState.isRunning) "Renouveler QR" else "Générer QR Internet",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (configuredRelayUrl.isBlank() && relayDraft.isBlank() && !internetSessionState.isRunning) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qr_relay_unconfigured_banner")
                            ) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = StatusAlert)
                                Text(
                                    "Aucun serveur relais HTTPS configuré. Aucun transfert Internet simulé : saisissez un relais HTTPS réel ou utilisez le Wi-Fi local.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                            }
                        } else if (configuredRelayUrl.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, tint = StatusEmerald)
                                Text(
                                    "Relais HTTPS enregistré : $configuredRelayUrl",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusEmerald
                                )
                            }
                        }

                        if (internetQrBitmap != null && internetSessionState.isRunning) {
                            val remainingSec = ((internetSessionState.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                            Image(
                                bitmap = internetQrBitmap.asImageBitmap(),
                                contentDescription = "QR Code Transfert Internet HTTPS",
                                modifier = Modifier
                                    .size(230.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .border(1.5.dp, SkyBlueGlow, RoundedCornerShape(22.dp))
                                    .testTag("qr_internet_image")
                            )
                            Text(
                                "Session : ${internetSessionState.sessionId} • Expire dans ${remainingSec / 60}m ${remainingSec % 60}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = SilverText
                            )
                            OutlinedButton(
                                onClick = onStopInternetRelay,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("qr_internet_stop_button")
                            ) {
                                Text("Annuler et révoquer le jeton", color = SilverCrisp)
                            }
                        }

                        if (internetSessionState.confirmedSubscriptionName != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusEmerald)
                                Text(
                                    "Validé sur TV : ${internetSessionState.confirmedSubscriptionName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusEmerald
                                )
                            }
                        }

                        if (!internetSessionState.errorMessage.isNullOrBlank()) {
                            Text(
                                internetSessionState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusAlert,
                                modifier = Modifier.testTag("qr_internet_error_text")
                            )
                        } else if (internetSessionState.statusMessage.isNotBlank()) {
                            Text(
                                internetSessionState.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneSenderTab(
    savedSubscriptions: List<SubscriptionEntity>,
    onSendToTv: (String, QrTransferPayload) -> Unit
) {
    val context = LocalContext.current
    var tvUrl by remember { mutableStateOf("") }
    var subName by remember { mutableStateOf("") }
    var subType by remember { mutableStateOf(SubscriptionType.XTREAM) }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    var showLive by remember { mutableStateOf(true) }
    var showMovies by remember { mutableStateOf(true) }
    var showSeries by remember { mutableStateOf(true) }

    var showScanner by remember { mutableStateOf(false) }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
        if (granted) showScanner = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (savedSubscriptions.isNotEmpty()) {
            item {
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pré-remplir depuis un abonnement enregistré :", style = MaterialTheme.typography.labelLarge, color = SilverCrisp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(savedSubscriptions) { s ->
                                FilterChip(
                                    selected = subName == s.name && serverUrl == s.serverUrl,
                                    onClick = {
                                        subName = s.name
                                        subType = enumValues<SubscriptionType>().firstOrNull { it.name == s.type } ?: SubscriptionType.XTREAM
                                        serverUrl = s.serverUrl
                                        username = s.username
                                        password = CredentialVault.decrypt(s.encryptedPassword)
                                        mac = s.macAddress
                                        showLive = s.showLive
                                        showMovies = s.showMovies
                                        showSeries = s.showSeries
                                    },
                                    label = { Text(s.name) },
                                    shape = RoundedCornerShape(50)
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Envoyer un abonnement vers une TV", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    Text(
                        "Compatible QR Wi-Fi local (http://...) et QR Internet Relais HTTPS (https://...#k=...).",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = tvUrl,
                            onValueChange = { tvUrl = it },
                            label = { Text("URL / Jeton QR (LAN ou HTTPS)") },
                            shape = RoundedCornerShape(18.dp),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_phone_url_input")
                        )
                        Button(
                            onClick = {
                                if (hasCameraPerm) showScanner = !showScanner
                                else permLauncher.launch(Manifest.permission.CAMERA)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Scanner")
                        }
                    }

                    if (showScanner && hasCameraPerm) {
                        QrCameraScannerPreview(
                            onDecoded = { code ->
                                tvUrl = code
                                showScanner = false
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubscriptionType.entries.forEach { t ->
                            FilterChip(selected = subType == t, onClick = { subType = t }, label = { Text(t.name) }, shape = RoundedCornerShape(50))
                        }
                    }

                    OutlinedTextField(value = subName, onValueChange = { subName = it }, label = { Text("Nom") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("URL Serveur / M3U / Portail") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
                    if (subType == SubscriptionType.XTREAM) {
                        OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Utilisateur") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Mot de passe") },
                            shape = RoundedCornerShape(18.dp),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (subType == SubscriptionType.STALKER) {
                        OutlinedTextField(value = mac, onValueChange = { mac = it }, label = { Text("MAC") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubscriptionSectionToggleChip(
                            label = "القنوات",
                            icon = Icons.Default.LiveTv,
                            enabled = showLive,
                            tag = "qr_toggle_live",
                            onToggle = { showLive = !showLive }
                        )
                        SubscriptionSectionToggleChip(
                            label = "الأفلام",
                            icon = Icons.Default.Movie,
                            enabled = showMovies,
                            tag = "qr_toggle_movies",
                            onToggle = { showMovies = !showMovies }
                        )
                        SubscriptionSectionToggleChip(
                            label = "المسلسلات",
                            icon = Icons.Default.Tv,
                            enabled = showSeries,
                            tag = "qr_toggle_series",
                            onToggle = { showSeries = !showSeries }
                        )
                    }

                    var sendFocused by remember { mutableStateOf(false) }
                    Button(
                        enabled = tvUrl.isNotBlank() && serverUrl.isNotBlank(),
                        onClick = {
                            onSendToTv(
                                tvUrl,
                                QrTransferPayload(
                                    name = subName.ifBlank { "Abonnement TV" },
                                    type = subType,
                                    serverUrl = serverUrl,
                                    username = username,
                                    password = password,
                                    macAddress = mac,
                                    showLive = showLive,
                                    showMovies = showMovies,
                                    showSeries = showSeries
                                )
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { sendFocused = it.isFocused }
                            .orbitingGoldenFocusGlow(sendFocused, cornerRadius = 24.dp, strokeWidth = 2.dp)
                            .testTag("qr_phone_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = RokhouIconColors.tint(sendFocused, true))
                        Spacer(Modifier.width(8.dp))
                        Text("Transmettre à la TV", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun QrCameraScannerPreview(onDecoded: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val reader = remember { MultiFormatReader() }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundProvider?.unbindAll() }
            executor.shutdown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, SilverBorder, RoundedCornerShape(22.dp))
    ) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val provider = cameraProviderFuture.get()
                    boundProvider = provider
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { imageProxy ->
                        try {
                            val plane = imageProxy.planes[0]
                            val buffer = plane.buffer
                            val bytes = ByteArray(buffer.remaining())
                            buffer.get(bytes)
                            val source = PlanarYUVLuminanceSource(
                                bytes,
                                imageProxy.width,
                                imageProxy.height,
                                0,
                                0,
                                imageProxy.width,
                                imageProxy.height,
                                false
                            )
                            val bitmap = BinaryBitmap(HybridBinarizer(source))
                            val result = reader.decodeWithState(bitmap)
                            if (!result.text.isNullOrBlank()) {
                                val decoded = result.text
                                ContextCompat.getMainExecutor(ctx).execute {
                                    onDecoded(decoded)
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            imageProxy.close()
                        }
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
