package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.launcher.SystemControlShortcuts
import com.example.data.local.ChannelEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.VodEntity
import com.example.data.services.StreamingPlatformEntry
import com.example.i18n.AppLanguage
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldDeep
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Luxury optional OLED-friendly Screensaver with calm ambient motion,
 * large digital clock/date, and immediate dismissal on any key press or touch.
 */
@Composable
fun LuxuryScreensaverOverlay(
    visible: Boolean,
    language: AppLanguage,
    cityLabel: String,
    weatherSummary: String?,
    reduceEffects: Boolean,
    onDismiss: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(visible) {
        while (visible) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val drift = if (!reduceEffects && visible) {
        val inf = rememberInfiniteTransition(label = "ss_drift")
        val valF by inf.animateFloat(
            initialValue = -14f,
            targetValue = 14f,
            animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "ss_y"
        )
        valF
    } else 0f

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(600)),
        exit = fadeOut(tween(300))
    ) {
        val timeText = remember(nowMillis) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
        }
        val dateText = remember(nowMillis, language) {
            SimpleDateFormat("EEEE, d MMMM yyyy", Locale(language.code)).format(Date(nowMillis))
        }
        val interaction = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF030710))
                .focusable()
                .onPreviewKeyEvent {
                    onDismiss()
                    true
                }
                .clickable(interactionSource = interaction, indication = null) { onDismiss() }
                .testTag("luxury_screensaver_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_wall_gold_obsidian_1797931298647),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.55f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x6602050B))
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.graphicsLayer { translationY = drift }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_rokhou_3d_r_mark),
                    contentDescription = "ROKHOU",
                    modifier = Modifier.size(64.dp).alpha(0.9f)
                )
                Text(
                    text = timeText,
                    fontSize = 84.sp,
                    fontWeight = FontWeight.ExtraLight,
                    letterSpacing = 6.sp,
                    color = SilverCrisp.copy(alpha = 0.94f)
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleMedium,
                    color = SubtleGold.copy(alpha = 0.85f),
                    letterSpacing = 1.5.sp
                )
                if (cityLabel.isNotBlank() || !weatherSummary.isNullOrBlank()) {
                    Text(
                        text = listOfNotNull(cityLabel.takeIf { it.isNotBlank() }, weatherSummary).joinToString("  •  "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverText.copy(alpha = 0.72f)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = when (language) {
                        AppLanguage.AR -> "المس الشاشة أو اضغط أي زر للمتابعة"
                        AppLanguage.EN -> "Touch or press any key to resume"
                        AppLanguage.FR -> "Touchez ou appuyez sur une touche pour reprendre"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted.copy(alpha = 0.65f)
                )
            }
        }
    }
}

/**
 * Elegant Quick Control Center using strictly Android-permitted system settings shortcuts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickControlCenterSheet(
    language: AppLanguage,
    economyMode: Boolean,
    screensaverEnabled: Boolean,
    onToggleEconomyMode: (Boolean) -> Unit,
    onToggleScreensaver: (Boolean) -> Unit,
    onLaunchScreensaverNow: () -> Unit,
    onOpenWallpapers: () -> Unit,
    onOpenDeviceMonitor: () -> Unit,
    onOpenSettings: () -> Unit,
    onStatusMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF5070E1A),
        contentColor = SilverCrisp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 8.dp)
                .testTag("quick_control_center_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (language) {
                        AppLanguage.AR -> "مركز التحكم السريع"
                        AppLanguage.EN -> "Quick Control Center"
                        AppLanguage.FR -> "Centre de contrôle rapide"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = SubtleGold,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = SilverText)
                }
            }

            // System-permitted shortcuts row (no fake toggles!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ControlTile(
                    icon = Icons.Default.Wifi,
                    label = "Wi-Fi",
                    modifier = Modifier.weight(1f).testTag("ctrl_wifi"),
                    onClick = {
                        if (!SystemControlShortcuts.openWifiSettings(context)) {
                            onStatusMessage("إعدادات Wi-Fi غير متاحة على هذا الجهاز.")
                        }
                    }
                )
                ControlTile(
                    icon = Icons.Default.Bluetooth,
                    label = "Bluetooth",
                    modifier = Modifier.weight(1f).testTag("ctrl_bluetooth"),
                    onClick = {
                        if (!SystemControlShortcuts.openBluetoothSettings(context)) {
                            onStatusMessage("إعدادات Bluetooth غير متاحة.")
                        }
                    }
                )
                ControlTile(
                    icon = Icons.Default.VolumeUp,
                    label = when (language) { AppLanguage.AR -> "الصوت"; AppLanguage.EN -> "Sound"; AppLanguage.FR -> "Son" },
                    modifier = Modifier.weight(1f).testTag("ctrl_sound"),
                    onClick = {
                        if (!SystemControlShortcuts.openSoundSettings(context)) {
                            onStatusMessage("إعدادات الصوت غير متاحة.")
                        }
                    }
                )
                ControlTile(
                    icon = Icons.Default.Brightness6,
                    label = when (language) { AppLanguage.AR -> "الشاشة"; AppLanguage.EN -> "Display"; AppLanguage.FR -> "Écran" },
                    modifier = Modifier.weight(1f).testTag("ctrl_display"),
                    onClick = {
                        if (!SystemControlShortcuts.openDisplaySettings(context)) {
                            onStatusMessage("إعدادات الشاشة غير متاحة.")
                        }
                    }
                )
            }

            HorizontalDivider(color = SubtleGold.copy(alpha = 0.16f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        when (language) { AppLanguage.AR -> "الوضع الاقتصادي (توفير RAM)"; AppLanguage.EN -> "Economy Mode (Save RAM)"; AppLanguage.FR -> "Mode économie (RAM)" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverCrisp
                    )
                    Text(
                        when (language) { AppLanguage.AR -> "يقلل الحركات والخلفيات الثقيلة"; AppLanguage.EN -> "Reduces animations & heavy visuals"; AppLanguage.FR -> "Réduit les animations" },
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
                Switch(checked = economyMode, onCheckedChange = onToggleEconomyMode)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        when (language) { AppLanguage.AR -> "شاشة التوقف الفاخرة"; AppLanguage.EN -> "Luxury Screensaver"; AppLanguage.FR -> "Écran de veille" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverCrisp
                    )
                    Text(
                        when (language) { AppLanguage.AR -> "ساعة رقمية هادئة مع خلفية داكنة"; AppLanguage.EN -> "Calm digital clock & obsidian backdrop"; AppLanguage.FR -> "Horloge digitale calme" },
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
                Switch(checked = screensaverEnabled, onCheckedChange = onToggleScreensaver)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onLaunchScreensaverNow()
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_start_screensaver")
                ) {
                    Icon(Icons.Default.NightlightRound, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(when (language) { AppLanguage.AR -> "تشغيل التوقف"; AppLanguage.EN -> "Screensaver"; AppLanguage.FR -> "Veille" }, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenWallpapers()
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_wallpapers")
                ) {
                    Icon(Icons.Default.Wallpaper, contentDescription = null, tint = SubtleGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(when (language) { AppLanguage.AR -> "الخلفيات"; AppLanguage.EN -> "Wallpapers"; AppLanguage.FR -> "Fonds" }, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenDeviceMonitor()
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_device_monitor")
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = SkyBlueBright, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(when (language) { AppLanguage.AR -> "الأداء والذاكرة"; AppLanguage.EN -> "Performance"; AppLanguage.FR -> "Perf." }, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        if (!SystemControlShortcuts.openDeviceInfo(context)) {
                            onDismiss()
                            onOpenSettings()
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_device_info")
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = SkyBlueBright, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(when (language) { AppLanguage.AR -> "حول الجهاز"; AppLanguage.EN -> "Device Info"; AppLanguage.FR -> "Appareil" }, maxLines = 1)
                }
            }

            Text(
                text = when (language) {
                    AppLanguage.AR -> "تُفتح إعدادات النظام الرسمية وفق صلاحيات Android دون مفاتيح وهمية."
                    AppLanguage.EN -> "Opens official Android settings panels without fake toggles."
                    AppLanguage.FR -> "Ouvre les paramètres officiels Android."
                },
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
            )
        }
    }
}

@Composable
private fun ControlTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) SubtleGold.copy(alpha = 0.16f) else Color(0x18FFFFFF))
            .border(
                width = if (focused) 1.5.dp else 0.7.dp,
                color = if (focused) SubtleGold else SubtleGold.copy(alpha = 0.22f),
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (focused) SubtleGold else SilverCrisp, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SilverText, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Full-screen elegant in-app platform experience overlay.
 * STRICT POLICY: NEVER auto-launches external apps or external browsers.
 * Searches the user's authorized in-app IPTV subscriptions via official catalog matching;
 * if no official in-app API / matching items exist, explains this honestly inside the app.
 */
@Composable
fun StreamingPlatformInAppOverlay(
    platform: StreamingPlatformEntry,
    language: AppLanguage,
    channels: List<ChannelEntity>,
    movies: List<VodEntity>,
    series: List<SeriesEntity>,
    hasActiveSubscription: Boolean,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayMovie: (VodEntity) -> Unit,
    onOpenSeries: (SeriesEntity) -> Unit,
    onNavigateSubscriptions: () -> Unit,
    onDismiss: () -> Unit
) {
    val brandTheme = remember(platform.id) { PlatformSubscriptionMatcher.brandTheme(platform.id) }
    val match = remember(platform.id, channels, movies, series) {
        PlatformSubscriptionMatcher.matchSubscriptionContent(platform.id, channels, movies, series, limitPerType = 20)
    }
    val logoScale = remember(platform.id) { Animatable(0.86f) }
    LaunchedEffect(platform.id) {
        logoScale.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(brandTheme.bgTop.copy(alpha = 0.98f), Color(0xFA030711), brandTheme.bgBottom)
                )
            )
            .onPreviewKeyEvent {
                if (it.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                    onDismiss()
                    true
                } else false
            }
            .testTag("platform_in_app_overlay")
    ) {
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .testTag("platform_overlay_close")
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = SilverCrisp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StreamingPlatformLogoMark(platformId = platform.id, compact = false)
                    Box(
                        modifier = Modifier
                            .width(90.dp)
                            .height(1.5.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, brandTheme.glow, Color.Transparent)))
                    )
                    Text(
                        text = when {
                            !match.isEmpty -> when (language) {
                                AppLanguage.AR -> "محتوى ${platform.name} المتوفر داخل اشتراكاتك (${match.totalCount})"
                                AppLanguage.EN -> "${platform.name} content inside your subscriptions (${match.totalCount})"
                                AppLanguage.FR -> "Contenu ${platform.name} dans vos abonnements (${match.totalCount})"
                            }
                            else -> when (language) {
                                AppLanguage.AR -> "لا توفر ${platform.name} واجهة برمجية رسمية تسمح بتصفح مكتبتها داخل التطبيق"
                                AppLanguage.EN -> "${platform.name} does not provide an official API for in-app library browsing"
                                AppLanguage.FR -> "${platform.name} ne fournit pas d'API officielle pour naviguer dans sa bibliothèque ici"
                            }
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = SilverCrisp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (match.isEmpty) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 16.dp)
                            .testTag("platform_no_official_api_notice")
                    ) {
                        Text(
                            text = when (language) {
                                AppLanguage.AR -> "حفاظاً على الشفافية والأمان، لم يتم نقلك تلقائياً خارج التطبيق ولم يتم عرض محتوى وهمي أو تجاوز أي حماية DRM. " +
                                    if (hasActiveSubscription) "لم يُعثر على عناصر مطابقة لـ ${platform.name} داخل اشتراكاتك المضافة حالياً."
                                    else "أضف اشتراكك القانوني (Xtream / M3U / Stalker) للبحث عن المحتوى المطابق داخل التطبيق."
                                AppLanguage.EN -> "For transparency and safety, you were not redirected outside the app and no fake content or DRM bypass is used. " +
                                    if (hasActiveSubscription) "No matching ${platform.name} entries were found in your active subscriptions."
                                    else "Add your authorized subscription (Xtream / M3U / Stalker) to browse matching content inside the app."
                                AppLanguage.FR -> "Par transparence, vous n'avez pas été redirigé vers une autre application et aucun contenu factice ni contournement DRM n'est utilisé. " +
                                    if (hasActiveSubscription) "Aucun élément correspondant à ${platform.name} n'a été trouvé dans vos abonnements."
                                    else "Ajoutez votre abonnement autorisé (Xtream / M3U / Stalker) pour parcourir le contenu compatible ici."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverText,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    onDismiss()
                                    onNavigateSubscriptions()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SubtleGold, contentColor = Color(0xFF0A0D14)),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("platform_overlay_go_subs")
                            ) {
                                Icon(Icons.Default.Subscriptions, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when (language) { AppLanguage.AR -> "إدارة اشتراكاتي"; AppLanguage.EN -> "Subscriptions"; AppLanguage.FR -> "Abonnements" },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(when (language) { AppLanguage.AR -> "رجوع"; AppLanguage.EN -> "Back"; AppLanguage.FR -> "Retour" }, color = SilverCrisp)
                            }
                        }
                    }
                }
            } else {
                if (match.channels.isNotEmpty()) {
                    item {
                        Text(
                            when (language) { AppLanguage.AR -> "قنوات مطابقة"; AppLanguage.EN -> "Matching Channels"; AppLanguage.FR -> "Chaînes correspondantes" },
                            style = MaterialTheme.typography.titleSmall,
                            color = SubtleGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(match.channels, key = { it.id }) { ch ->
                                CinemaPosterCard(
                                    title = ch.name,
                                    subtitle = ch.category,
                                    posterUrl = ch.logoUrl,
                                    isFavorite = false,
                                    badgeText = "LIVE",
                                    onClick = {
                                        onDismiss()
                                        onPlayChannel(ch)
                                    }
                                )
                            }
                        }
                    }
                }
                if (match.movies.isNotEmpty()) {
                    item {
                        Text(
                            when (language) { AppLanguage.AR -> "أفلام مطابقة"; AppLanguage.EN -> "Matching Movies"; AppLanguage.FR -> "Films correspondants" },
                            style = MaterialTheme.typography.titleSmall,
                            color = SubtleGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(match.movies, key = { it.id }) { m ->
                                CinemaPosterCard(
                                    title = m.title,
                                    subtitle = m.genre,
                                    posterUrl = m.posterUrl,
                                    isFavorite = false,
                                    badgeText = m.year.ifBlank { "VOD" },
                                    onClick = {
                                        onDismiss()
                                        onPlayMovie(m)
                                    }
                                )
                            }
                        }
                    }
                }
                if (match.series.isNotEmpty()) {
                    item {
                        Text(
                            when (language) { AppLanguage.AR -> "مسلسلات مطابقة"; AppLanguage.EN -> "Matching Series"; AppLanguage.FR -> "Séries correspondantes" },
                            style = MaterialTheme.typography.titleSmall,
                            color = SubtleGold,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(match.series, key = { it.id }) { s ->
                                CinemaPosterCard(
                                    title = s.title,
                                    subtitle = s.genre,
                                    posterUrl = s.posterUrl,
                                    isFavorite = false,
                                    badgeText = "SERIES",
                                    onClick = {
                                        onDismiss()
                                        onOpenSeries(s)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * On-demand Voice Search button using Android SpeechRecognizer.
 * Requests RECORD_AUDIO strictly when tapped; falls back gracefully to text search.
 */
@Composable
fun VoiceSearchIconButton(
    language: AppLanguage,
    onResultText: (String) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    val recognizerHolder = remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recognizerHolder.value?.destroy() }
            recognizerHolder.value = null
        }
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStatusMessage(
                when (language) {
                    AppLanguage.AR -> "البحث الصوتي غير متاح على هذا الجهاز — استخدم البحث النصي."
                    AppLanguage.EN -> "Voice search unavailable — please use text search."
                    AppLanguage.FR -> "Recherche vocale indisponible — utilisez la recherche texte."
                }
            )
            return
        }
        runCatching {
            recognizerHolder.value?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizerHolder.value = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { listening = true }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { listening = false }
                override fun onError(error: Int) {
                    listening = false
                    onStatusMessage(
                        when (language) {
                            AppLanguage.AR -> "لم يتم التقاط الصوت — يمكنك الكتابة مباشرة."
                            AppLanguage.EN -> "Could not capture voice — please type instead."
                            AppLanguage.FR -> "Voix non reconnue — saisissez votre recherche."
                        }
                    )
                }
                override fun onResults(results: Bundle?) {
                    listening = false
                    val top = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!top.isNullOrBlank()) onResultText(top)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == AppLanguage.AR) "ar-SA" else language.code)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            sr.startListening(intent)
        }.onFailure {
            listening = false
            onStatusMessage(
                when (language) {
                    AppLanguage.AR -> "تعذر تشغيل الميكروفون — استخدم البحث النصي."
                    AppLanguage.EN -> "Microphone unavailable — use text search."
                    AppLanguage.FR -> "Micro indisponible — utilisez le clavier."
                }
            )
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening()
        else onStatusMessage(
            when (language) {
                AppLanguage.AR -> "تم رفض إذن الميكروفون — يمكنك البحث بالكتابة في أي وقت."
                AppLanguage.EN -> "Microphone permission denied — text search remains available."
                AppLanguage.FR -> "Permission micro refusée — la recherche texte reste disponible."
            }
        )
    }

    IconButton(
        onClick = {
            if (listening) {
                runCatching { recognizerHolder.value?.stopListening() }
                listening = false
            } else {
                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) startListening() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        modifier = modifier.testTag("voice_search_button")
    ) {
        Icon(
            imageVector = if (listening) Icons.Default.Mic else Icons.Default.MicOff,
            contentDescription = "Voice search",
            tint = if (listening) SubtleGold else SilverText
        )
    }
}
