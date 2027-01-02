package com.example.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.runtime.rememberCoroutineScope
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import com.example.data.prefs.AudioLangPref
import com.example.data.prefs.SubtitleLangPref
import com.example.data.prefs.VideoQualityPref
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.RoyalCanvas
import com.example.ui.theme.RoyalPlayerScrim
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleGlow
import com.example.ui.theme.RoyalSurface
import com.example.ui.theme.RoyalSurfaceElevated
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueGlow
import com.example.ui.theme.SoftGold
import kotlinx.coroutines.delay

private enum class TrackSheetType { AUDIO, SUBTITLES, QUALITY, INFO, AI_TRANSLATE, SLEEP_TIMER, SPEED, ASPECT }

@OptIn(UnstableApi::class)
@Composable
fun RokhouPlayerScreen(
    request: PlaybackRequest,
    preferredQuality: VideoQualityPref,
    preferredAudio: AudioLangPref = AudioLangPref.AUTO,
    preferredSubtitle: SubtitleLangPref = SubtitleLangPref.OFF,
    networkTimeoutSec: Int = 15,
    autoReconnect: Boolean = true,
    hasPreviousChannel: Boolean,
    hasNextChannel: Boolean,
    hasNextEpisode: Boolean,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onNextEpisode: () -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    hasBackupSource: Boolean = false,
    backupSourceLabel: String? = null,
    onSwitchBackupSource: (() -> Unit)? = null,
    playbackHelpState: com.example.ai.AiLoadState<com.example.ai.PlaybackTroubleshootingAdvice> = com.example.ai.AiLoadState.Idle,
    onAskPlaybackHelp: ((errorDetail: String) -> Unit)? = null,
    playerCaptionState: com.example.ai.AiLoadState<String> = com.example.ai.AiLoadState.Idle,
    onTranslateCaption: ((text: String, targetLang: String) -> Unit)? = null,
    onClearCaption: (() -> Unit)? = null,
    onZapByNumber: ((channelNumber: Int) -> String?)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    var playbackSpeed by remember(request.streamUrl) { mutableFloatStateOf(1f) }
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var zapBuffer by remember { mutableStateOf("") }
    var zapFeedback by remember { mutableStateOf<String?>(null) }
    var zapFeedbackIsError by remember { mutableStateOf(false) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(request.resumePositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var volume by remember { mutableFloatStateOf(1f) }
    var isMuted by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<TrackSheetType?>(null) }
    var sleepTimerRemainingSec by remember { mutableIntStateOf(0) }
    var reconnectAttemptCount by remember(request.streamUrl) { mutableIntStateOf(0) }
    var mimelessRetryAttempted by remember(request.streamUrl) { mutableStateOf(false) }
    var uaFallbackIndex by remember(request.streamUrl) { mutableIntStateOf(0) }
    val streamCandidates = remember(request.streamUrl) {
        Media3Diagnostics.buildStreamCandidates(request.streamUrl).ifEmpty { listOf(request.streamUrl) }
    }
    var candidateIndex by remember(request.streamUrl) { mutableIntStateOf(0) }
    val customUserAgent = remember(request.headers) {
        request.headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value?.takeIf { it.isNotBlank() }
    }
    val initialUserAgent = customUserAgent ?: PLAYER_FALLBACK_USER_AGENTS.first()

    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var videoTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var currentTracksSnapshot by remember { mutableStateOf<Tracks?>(null) }

    val httpFactory = remember(networkTimeoutSec, request.headers) {
        Media3Diagnostics.createHttpDataSourceFactory(
            userAgent = initialUserAgent,
            networkTimeoutSec = networkTimeoutSec,
            extraHeaders = request.headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
        )
    }

    val exoPlayer = remember(context, httpFactory) {
        ExoPlayer.Builder(context)
            .setLoadControl(Media3Diagnostics.createLoadControl())
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context, Media3Diagnostics.createExtractorsFactory())
                    .setDataSourceFactory(httpFactory)
            )
            .build().apply {
                playWhenReady = true
            }
    }

    LaunchedEffect(playbackSpeed, exoPlayer) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(preferredQuality, preferredAudio, preferredSubtitle, exoPlayer) {
        val maxHeight = when (preferredQuality) {
            VideoQualityPref.FHD_1080 -> 1080
            VideoQualityPref.HD_720 -> 720
            VideoQualityPref.SD_480 -> 480
            VideoQualityPref.AUTO -> Int.MAX_VALUE
        }
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (maxHeight < Int.MAX_VALUE) {
            builder.setMaxVideoSize(Int.MAX_VALUE, maxHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }
        if (preferredAudio.code != null) {
            builder.setPreferredAudioLanguage(preferredAudio.code)
        } else {
            builder.setPreferredAudioLanguages()
        }
        if (preferredSubtitle == SubtitleLangPref.OFF) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            preferredSubtitle.code?.let { builder.setPreferredTextLanguage(it) }
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    LaunchedEffect(request.streamUrl) {
        errorMessage = null
        isBuffering = true
        uaFallbackIndex = 0
        candidateIndex = 0
        reconnectAttemptCount = 0
        mimelessRetryAttempted = false
        httpFactory.setUserAgent(initialUserAgent)
        exoPlayer.stop()
        exoPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(streamCandidates.first()))
        if (request.resumePositionMs > 2_000L && request.mediaType != "LIVE") {
            exoPlayer.seekTo(request.resumePositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Sleep timer countdown — gracefully pauses playback when timer finishes
    LaunchedEffect(sleepTimerRemainingSec) {
        if (sleepTimerRemainingSec > 0) {
            delay(1_000L)
            sleepTimerRemainingSec -= 1
            if (sleepTimerRemainingSec == 0) {
                exoPlayer.pause()
                isPlaying = false
            }
        }
    }

    DisposableEffect(exoPlayer, httpFactory, request.streamUrl, request.allowUserAgentFallback, autoReconnect, streamCandidates, initialUserAgent) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorMessage = null
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val activeUrl = streamCandidates.getOrElse(candidateIndex) { request.streamUrl }
                val restorePosMs = if (request.mediaType != "LIVE") {
                    maxOf(exoPlayer.currentPosition.coerceAtLeast(0L), currentPositionMs)
                } else 0L
                fun reloadWithPosition(item: MediaItem) {
                    isBuffering = true
                    exoPlayer.setMediaItem(item)
                    if (restorePosMs > 2_000L) {
                        exoPlayer.seekTo(restorePosMs)
                    }
                    exoPlayer.prepare()
                    exoPlayer.play()
                }
                if (Media3Diagnostics.shouldRetryWithFallbackUserAgent(error) &&
                    request.allowUserAgentFallback &&
                    uaFallbackIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex
                ) {
                    uaFallbackIndex += 1
                    httpFactory.setUserAgent(PLAYER_FALLBACK_USER_AGENTS[uaFallbackIndex])
                    reloadWithPosition(Media3Diagnostics.buildMediaItem(activeUrl))
                    return
                }
                if (Media3Diagnostics.shouldRetryWithStreamOrUserAgentFallback(error)) {
                    if (candidateIndex < streamCandidates.lastIndex) {
                        candidateIndex += 1
                        uaFallbackIndex = 0
                        mimelessRetryAttempted = false
                        httpFactory.setUserAgent(initialUserAgent)
                        reloadWithPosition(Media3Diagnostics.buildMediaItem(streamCandidates[candidateIndex]))
                        return
                    }
                    if (request.allowUserAgentFallback && uaFallbackIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex) {
                        uaFallbackIndex += 1
                        httpFactory.setUserAgent(PLAYER_FALLBACK_USER_AGENTS[uaFallbackIndex])
                        reloadWithPosition(Media3Diagnostics.buildMediaItem(activeUrl))
                        return
                    }
                }
                val isParsingError = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED
                if (isParsingError && !mimelessRetryAttempted) {
                    mimelessRetryAttempted = true
                    reloadWithPosition(MediaItem.fromUri(activeUrl))
                    return
                }
                if (autoReconnect && reconnectAttemptCount < 2) {
                    reconnectAttemptCount += 1
                    isBuffering = true
                    if (restorePosMs > 2_000L) {
                        exoPlayer.seekTo(restorePosMs)
                    }
                    exoPlayer.prepare()
                    exoPlayer.play()
                } else {
                    isBuffering = false
                    if (request.mediaType != "LIVE" && restorePosMs > 2_000L) {
                        onSaveProgress(restorePosMs, exoPlayer.duration.coerceAtLeast(0L))
                    }
                    errorMessage = Media3Diagnostics.formatPlayerErrorDiagnostic(error)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracksSnapshot = tracks
                val aList = mutableListOf<TrackOption>()
                val sList = mutableListOf<TrackOption>()
                val vList = mutableListOf<TrackOption>()
                tracks.groups.forEachIndexed { gIdx, group ->
                    for (tIdx in 0 until group.length) {
                        val format = group.getTrackFormat(tIdx)
                        val selected = group.isTrackSelected(tIdx)
                        when (group.type) {
                            C.TRACK_TYPE_AUDIO -> {
                                val lang = format.language ?: "Audio"
                                val ch = if (format.channelCount > 0) "${format.channelCount}ch" else ""
                                aList.add(TrackOption(gIdx, tIdx, "$lang ${format.label.orEmpty()} $ch".trim(), selected))
                            }
                            C.TRACK_TYPE_TEXT -> {
                                val lang = format.language ?: "Sous-titres"
                                sList.add(TrackOption(gIdx, tIdx, "$lang ${format.label.orEmpty()}".trim(), selected))
                            }
                            C.TRACK_TYPE_VIDEO -> {
                                val res = if (format.height > 0) "${format.height}p" else "Auto"
                                val kbps = if (format.bitrate > 0) " (${format.bitrate / 1000} kbps)" else ""
                                vList.add(TrackOption(gIdx, tIdx, "$res$kbps", selected))
                            }
                        }
                    }
                }
                audioTracks = aList
                subtitleTracks = sList
                videoTracks = vList
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            onSaveProgress(pos, dur)
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
            activity?.let { act ->
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    LaunchedEffect(isFullscreen) {
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (isFullscreen) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    LaunchedEffect(exoPlayer, request.itemId) {
        var tick = 0
        while (true) {
            currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            tick++
            if (tick % 5 == 0 && exoPlayer.isPlaying) {
                onSaveProgress(currentPositionMs, durationMs)
            }
            delay(1000L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, activeSheet) {
        if (controlsVisible && isPlaying && activeSheet == null) {
            delay(4500L)
            controlsVisible = false
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onSaveProgress(exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
            onBack()
        }
    }

    val lastChannelSwitchMs = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val switchChannelThrottled: (() -> Unit) -> Boolean = { action ->
        val now = android.os.SystemClock.elapsedRealtime()
        val prev = lastChannelSwitchMs.get()
        if (now - prev >= 320L && lastChannelSwitchMs.compareAndSet(prev, now)) {
            action()
        }
        true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RoyalBlueDeep)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val isRepeat = ev.nativeKeyEvent.repeatCount > 0
                // Never hijack D-pad navigation when a bottom sheet is open
                if (activeSheet != null) return@onPreviewKeyEvent false

                // TiviMate-style numeric zapping: type a channel number on the remote.
                if (request.mediaType == "LIVE" && onZapByNumber != null) {
                    val digit = zapDigitFromKeyCode(ev.nativeKeyEvent.keyCode)
                    if (digit != null) {
                        controlsVisible = false
                        val updated = ChannelNumberZap.append(zapBuffer, digit)
                        zapBuffer = updated
                        zapFeedback = "Chaîne $updated"
                        zapFeedbackIsError = false
                        scope.launch {
                            delay(1100L)
                            if (zapBuffer == updated) {
                                val number = ChannelNumberZap.parse(updated)
                                val targetName = number?.let { onZapByNumber(it) }
                                zapBuffer = ""
                                if (targetName != null) {
                                    zapFeedback = "▶ $targetName"
                                } else {
                                    zapFeedback = "Chaîne $updated introuvable"
                                    zapFeedbackIsError = true
                                }
                                delay(1600L)
                                if (zapBuffer.isEmpty()) zapFeedback = null
                            }
                        }
                        return@onPreviewKeyEvent true
                    }
                }

                when (ev.key) {
                    Key.MediaPlayPause -> {
                        controlsVisible = true
                        if (!isRepeat) {
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                                if (request.mediaType != "LIVE") {
                                    onSaveProgress(exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                                }
                            } else {
                                exoPlayer.play()
                            }
                        }
                        true
                    }
                    Key.Spacebar, Key.DirectionCenter, Key.Enter -> {
                        if (controlsVisible) {
                            // Let focused player control buttons receive OK/Enter directly
                            false
                        } else {
                            controlsVisible = true
                            if (!isRepeat) {
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                    if (request.mediaType != "LIVE") {
                                        onSaveProgress(exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                                    }
                                } else {
                                    exoPlayer.play()
                                }
                            }
                            true
                        }
                    }
                    Key.MediaRewind -> {
                        controlsVisible = true
                        exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                        true
                    }
                    Key.MediaFastForward -> {
                        controlsVisible = true
                        exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                        true
                    }
                    Key.ChannelUp, Key.MediaNext -> {
                        controlsVisible = true
                        if (isRepeat) true
                        else when {
                            request.mediaType == "LIVE" && hasNextChannel -> switchChannelThrottled(onNextChannel)
                            hasNextEpisode -> switchChannelThrottled(onNextEpisode)
                            else -> false
                        }
                    }
                    Key.ChannelDown, Key.MediaPrevious -> {
                        controlsVisible = true
                        if (isRepeat) true
                        else if (request.mediaType == "LIVE" && hasPreviousChannel) {
                            switchChannelThrottled(onPreviousChannel)
                        } else false
                    }
                    Key.DirectionLeft -> {
                        if (controlsVisible) false
                        else {
                            controlsVisible = true
                            if (request.mediaType == "LIVE" && hasPreviousChannel) {
                                if (isRepeat) true else switchChannelThrottled(onPreviousChannel)
                            } else {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                true
                            }
                        }
                    }
                    Key.DirectionRight -> {
                        if (controlsVisible) false
                        else {
                            controlsVisible = true
                            if (request.mediaType == "LIVE" && hasNextChannel) {
                                if (isRepeat) true else switchChannelThrottled(onNextChannel)
                            } else {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                                true
                            }
                        }
                    }
                    Key.DirectionUp -> {
                        if (controlsVisible) false
                        else {
                            controlsVisible = true
                            when {
                                request.mediaType == "LIVE" && hasNextChannel -> {
                                    if (isRepeat) true else switchChannelThrottled(onNextChannel)
                                }
                                hasNextEpisode -> {
                                    if (isRepeat) true else switchChannelThrottled(onNextEpisode)
                                }
                                else -> false
                            }
                        }
                    }
                    Key.DirectionDown -> {
                        if (controlsVisible) false
                        else {
                            controlsVisible = true
                            if (request.mediaType == "LIVE" && hasPreviousChannel) {
                                if (isRepeat) true else switchChannelThrottled(onPreviousChannel)
                            } else false
                        }
                    }
                    Key.MediaStop -> {
                        controlsVisible = true
                        exoPlayer.stop()
                        isPlaying = false
                        true
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { controlsVisible = !controlsVisible }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    player = exoPlayer
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = aspectMode.toResizeMode()
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                color = SkyBlueGlow,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (errorMessage != null) {
            Surface(
                color = RoyalCanvas.copy(alpha = 0.94f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .border(1.2.dp, SkyBlueGlow.copy(alpha = 0.8f), RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Erreur de lecture", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = SilverText)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                errorMessage = null
                                isBuffering = true
                                candidateIndex = 0
                                uaFallbackIndex = 0
                                reconnectAttemptCount = 0
                                httpFactory.setUserAgent(initialUserAgent)
                                exoPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(streamCandidates.first()))
                                exoPlayer.prepare()
                                exoPlayer.play()
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Reconnecter")
                        }
                        if (hasBackupSource && onSwitchBackupSource != null) {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    onSwitchBackupSource()
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = SkyBlueGlow, contentColor = RoyalCanvas),
                                modifier = Modifier.testTag("player_switch_backup_btn")
                            ) {
                                Text(backupSourceLabel?.take(16) ?: "مصدر بديل", maxLines = 1)
                            }
                        }
                        Button(
                            onClick = onBack,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalSurfaceElevated, contentColor = SilverCrisp)
                        ) {
                            Text("Retour")
                        }
                    }
                    if (onAskPlaybackHelp != null) {
                        when (playbackHelpState) {
                            is com.example.ai.AiLoadState.Idle -> {
                                androidx.compose.material3.TextButton(
                                    onClick = { onAskPlaybackHelp(errorMessage.orEmpty()) },
                                    modifier = Modifier.testTag("player_ask_ai_help_btn")
                                ) {
                                    Text("تشخيص ذكي للمشكلة • AI", color = SoftGold)
                                }
                            }
                            is com.example.ai.AiLoadState.Loading -> {
                                Text("جارٍ تحليل سبب التوقف بالذكاء...", style = MaterialTheme.typography.bodySmall, color = SkyBlueGlow)
                            }
                            is com.example.ai.AiLoadState.Success -> {
                                Surface(
                                    color = RoyalBluePrimary.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.8.dp, SoftGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(playbackHelpState.data.headline, style = MaterialTheme.typography.labelLarge, color = SoftGold)
                                        Text(playbackHelpState.data.rootCause, style = MaterialTheme.typography.bodySmall, color = SilverCrisp)
                                        Text("الحل المقترح: ${playbackHelpState.data.recommendedStep}", style = MaterialTheme.typography.bodySmall, color = SkyBlueGlow)
                                    }
                                }
                            }
                            is com.example.ai.AiLoadState.Error -> {
                                Text(playbackHelpState.message, style = MaterialTheme.typography.bodySmall, color = SoftGold)
                            }
                        }
                    }
                }
            }
        }

        // Numeric channel zapping feedback (visible even when controls are hidden)
        zapFeedback?.let { feedback ->
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 28.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(RoyalBlueDeep.copy(alpha = 0.92f))
                    .border(
                        1.dp,
                        if (zapFeedbackIsError) Color(0xFFFF6B81) else SoftGold,
                        RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .testTag("player_zap_overlay")
            ) {
                Text(
                    feedback,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (zapFeedbackIsError) Color(0xFFFF6B81) else SoftGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (playbackSpeed != 1f || aspectMode != VideoAspectMode.FIT) {
            Text(
                buildString {
                    if (playbackSpeed != 1f) append(PlaybackSpeedController.label(playbackSpeed))
                    if (playbackSpeed != 1f && aspectMode != VideoAspectMode.FIT) append(" · ")
                    if (aspectMode != VideoAspectMode.FIT) append(aspectMode.label)
                },
                style = MaterialTheme.typography.labelMedium,
                color = SoftGold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 24.dp)
                    .clip(RoundedCornerShape(50))
                    .background(RoyalBlueDeep.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("player_active_indicators")
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                RoyalPlayerScrim,
                                Color.Transparent,
                                RoyalPurple.copy(alpha = 0.65f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Top HUD
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = {
                                onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                                onBack()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(RoyalSurfaceElevated.copy(alpha = 0.84f))
                                .border(1.dp, SilverBorder, CircleShape)
                                .testTag("player_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = SilverCrisp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = request.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = SilverCrisp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (request.subtitle.isNotBlank()) {
                                Text(
                                    text = request.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (sleepTimerRemainingSec > 0) {
                            Text(
                                text = "${(sleepTimerRemainingSec + 59) / 60}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (onTranslateCaption != null) {
                            IconButton(
                                onClick = { activeSheet = TrackSheetType.AI_TRANSLATE },
                                modifier = Modifier.testTag("player_ai_translate_btn")
                            ) {
                                Icon(Icons.Default.Translate, contentDescription = "ترجمة ذكية", tint = SkyBlueBright)
                            }
                        }
                        IconButton(
                            onClick = { activeSheet = TrackSheetType.SLEEP_TIMER },
                            modifier = Modifier.testTag("player_sleep_timer_btn")
                        ) {
                            Icon(
                                Icons.Default.Bedtime,
                                contentDescription = "مؤقت النوم",
                                tint = if (sleepTimerRemainingSec > 0) SoftGold else SilverCrisp
                            )
                        }
                        IconButton(onClick = { activeSheet = TrackSheetType.AUDIO }) {
                            Icon(Icons.Default.Audiotrack, contentDescription = "Audio", tint = SilverCrisp)
                        }
                        IconButton(onClick = { activeSheet = TrackSheetType.SUBTITLES }) {
                            Icon(Icons.Default.ClosedCaption, contentDescription = "Sous-titres", tint = SilverCrisp)
                        }
                        IconButton(onClick = { activeSheet = TrackSheetType.QUALITY }) {
                            Icon(Icons.Default.HighQuality, contentDescription = "Qualité", tint = SoftGold)
                        }
                        IconButton(
                            onClick = { activeSheet = TrackSheetType.SPEED },
                            modifier = Modifier.testTag("player_speed_button")
                        ) {
                            Text(
                                PlaybackSpeedController.label(playbackSpeed),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (playbackSpeed == 1f) SilverCrisp else SoftGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = { activeSheet = TrackSheetType.ASPECT },
                            modifier = Modifier.testTag("player_aspect_button")
                        ) {
                            Text(
                                if (aspectMode == VideoAspectMode.FIT) "▭" else "⛶",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (aspectMode == VideoAspectMode.FIT) SilverCrisp else SkyBlueBright
                            )
                        }
                        IconButton(onClick = { activeSheet = TrackSheetType.INFO }) {
                            Icon(Icons.Default.Info, contentDescription = "Infos programme", tint = SilverCrisp)
                        }
                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(
                                if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "Plein écran",
                                tint = SilverCrisp
                            )
                        }
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (request.mediaType == "LIVE") {
                        IconButton(
                            onClick = onPreviousChannel,
                            enabled = hasPreviousChannel,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(RoyalSurfaceElevated.copy(alpha = 0.86f))
                                .border(1.dp, SilverBorder, CircleShape)
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Chaîne précédente", tint = SilverCrisp)
                        }
                    } else {
                        IconButton(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(RoyalSurfaceElevated.copy(alpha = 0.86f))
                                .border(1.dp, SilverBorder, CircleShape)
                        ) {
                            Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = SilverCrisp)
                        }
                    }

                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(RoyalBluePrimary, SkyBlueGlow, RoyalPurpleGlow)))
                            .border(1.5.dp, SoftGold.copy(alpha = 0.8f), CircleShape)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Lecture / Pause",
                            tint = SilverCrisp,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            exoPlayer.stop()
                            isPlaying = false
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(RoyalSurfaceElevated.copy(alpha = 0.86f))
                            .border(1.dp, SilverBorder, CircleShape)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Arrêt", tint = SilverCrisp)
                    }

                    if (request.mediaType == "LIVE") {
                        IconButton(
                            onClick = onNextChannel,
                            enabled = hasNextChannel,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(RoyalSurfaceElevated.copy(alpha = 0.86f))
                                .border(1.dp, SilverBorder, CircleShape)
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Chaîne suivante", tint = SilverCrisp)
                        }
                    } else {
                        IconButton(
                            onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(RoyalSurfaceElevated.copy(alpha = 0.86f))
                                .border(1.dp, SilverBorder, CircleShape)
                        ) {
                            Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = SilverCrisp)
                        }
                    }
                }

                // Bottom Bar: Seekbar + Volume + Reconnect + Next Episode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (request.mediaType != "LIVE" && durationMs > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(formatDurationMs(currentPositionMs), style = MaterialTheme.typography.labelSmall, color = SilverCrisp)
                            Slider(
                                value = currentPositionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                onValueChange = { pos -> exoPlayer.seekTo(pos.toLong()) },
                                valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = SilverCrisp,
                                    activeTrackColor = SkyBlueGlow,
                                    inactiveTrackColor = SilverBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp)
                            )
                            Text(formatDurationMs(durationMs), style = MaterialTheme.typography.labelSmall, color = SilverText)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (request.mediaType == "LIVE") {
                                Surface(
                                    color = RoyalBluePrimary,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.border(0.8.dp, SkyBlueBright.copy(alpha = 0.6f), RoundedCornerShape(50))
                                ) {
                                    Text(
                                        "EN DIRECT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverCrisp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                            }
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer.volume = if (isMuted) 0f else volume
                                }
                            ) {
                                Icon(
                                    if (isMuted || volume == 0f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Muet",
                                    tint = SilverCrisp
                                )
                            }
                            Slider(
                                value = if (isMuted) 0f else volume,
                                onValueChange = { v ->
                                    volume = v
                                    isMuted = v == 0f
                                    exoPlayer.volume = v
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = SilverCrisp,
                                    activeTrackColor = SkyBlueGlow,
                                    inactiveTrackColor = SilverBorder
                                ),
                                modifier = Modifier.width(110.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    errorMessage = null
                                    isBuffering = true
                                    exoPlayer.prepare()
                                    exoPlayer.play()
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalSurfaceElevated, contentColor = SilverCrisp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reconnecter")
                            }
                            if (hasNextEpisode) {
                                Button(
                                    onClick = onNextEpisode,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp)
                                ) {
                                    Text("Épisode suivant", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        // Floating AI Translated Caption Overlay (remains readable even when HUD auto-hides)
        if (playerCaptionState is com.example.ai.AiLoadState.Success) {
            Surface(
                color = RoyalCanvas.copy(alpha = 0.84f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = if (controlsVisible) 108.dp else 28.dp)
                    .clickable { onClearCaption?.invoke() }
                    .testTag("player_ai_caption_overlay")
            ) {
                Text(
                    text = playerCaptionState.data,
                    style = MaterialTheme.typography.titleMedium,
                    color = SilverCrisp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (activeSheet != null) {
        when (activeSheet!!) {
            TrackSheetType.AI_TRANSLATE -> {
                PlayerAiTranslateSheet(
                    title = request.title,
                    subtitle = request.subtitle.ifBlank { request.programInfo },
                    captionState = playerCaptionState,
                    onTranslate = { txt, lang -> onTranslateCaption?.invoke(txt, lang) },
                    onClear = { onClearCaption?.invoke() },
                    onDismiss = { activeSheet = null }
                )
            }
            TrackSheetType.SLEEP_TIMER -> {
                PlayerSleepTimerSheet(
                    remainingMinutes = (sleepTimerRemainingSec + 59) / 60,
                    onSelectMinutes = { mins ->
                        sleepTimerRemainingSec = mins * 60
                        activeSheet = null
                    },
                    onDismiss = { activeSheet = null }
                )
            }
            TrackSheetType.SPEED -> {
                PlayerSpeedSheet(
                    currentSpeed = playbackSpeed,
                    onSelectSpeed = { chosen ->
                        playbackSpeed = PlaybackSpeedController.normalize(chosen)
                        activeSheet = null
                    },
                    onDismiss = { activeSheet = null }
                )
            }
            TrackSheetType.ASPECT -> {
                PlayerAspectSheet(
                    currentMode = aspectMode,
                    onSelectMode = { chosen ->
                        aspectMode = chosen
                        activeSheet = null
                    },
                    onDismiss = { activeSheet = null }
                )
            }
            else -> {
                TrackSelectorSheet(
                    type = activeSheet!!,
                    audioTracks = audioTracks,
                    subtitleTracks = subtitleTracks,
                    videoTracks = videoTracks,
                    programInfo = request.programInfo.ifBlank { "${request.title}\n${request.subtitle}" },
                    onSelectTrack = { opt ->
                        val tracks = currentTracksSnapshot ?: return@TrackSelectorSheet
                        val group = tracks.groups.getOrNull(opt.groupIndex) ?: return@TrackSelectorSheet
                        val override = TrackSelectionOverride(group.mediaTrackGroup, opt.trackIndex)
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                            .setOverrideForType(override)
                            .build()
                        activeSheet = null
                    },
                    onDisableSubtitles = {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                        activeSheet = null
                    },
                    onDismiss = { activeSheet = null }
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerAiTranslateSheet(
    title: String,
    subtitle: String,
    captionState: com.example.ai.AiLoadState<String>,
    onTranslate: (String, String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var customLine by remember { mutableStateOf(listOf(title, subtitle).filter { it.isNotBlank() }.joinToString(" — ")) }
    var targetLang by remember { mutableStateOf("ar") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = RoyalCanvas,
        contentColor = SilverCrisp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("المترجم الذكي والترجمة الفورية • AI", style = MaterialTheme.typography.titleLarge, color = SkyBlueBright, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ar" to "العربية", "fr" to "Français", "en" to "English").forEach { (code, label) ->
                    androidx.compose.material3.FilterChip(
                        selected = targetLang == code,
                        onClick = { targetLang = code },
                        label = { Text(label) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
            androidx.compose.material3.OutlinedTextField(
                value = customLine,
                onValueChange = { customLine = it },
                label = { Text("اكتب أو الصق جملة / عنوان / وصف للترجمة") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = customLine.isNotBlank(),
                    onClick = { onTranslate(customLine, targetLang) },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ترجمة وعرض على الشاشة")
                }
                androidx.compose.material3.OutlinedButton(onClick = onClear, shape = RoundedCornerShape(50)) {
                    Text("إخفاء", color = SilverText)
                }
            }
            when (captionState) {
                is com.example.ai.AiLoadState.Loading -> Text("جارٍ الترجمة بالذكاء...", color = SkyBlueGlow)
                is com.example.ai.AiLoadState.Success -> {
                    Surface(color = SkyBlueBright.copy(alpha = 0.16f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(captionState.data, color = SilverCrisp, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(12.dp))
                    }
                }
                is com.example.ai.AiLoadState.Error -> Text(captionState.message, color = SoftGold)
                else -> Unit
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Vitesse de lecture", style = MaterialTheme.typography.titleLarge, color = SilverCrisp, fontWeight = FontWeight.Bold)
            Text("Raccourci télécommande : ⏩ / ⏪ pendant la lecture.", style = MaterialTheme.typography.bodySmall, color = SilverText)
            PlaybackSpeedController.options.forEach { speed ->
                val selected = PlaybackSpeedController.normalize(currentSpeed) == speed
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) RoyalBluePrimary.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { onSelectSpeed(speed) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        PlaybackSpeedController.label(speed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) SoftGold else SilverCrisp,
                        fontWeight = if (speed == 1f) FontWeight.Bold else FontWeight.Normal
                    )
                    if (selected) Text("✓", color = SoftGold, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerAspectSheet(
    currentMode: VideoAspectMode,
    onSelectMode: (VideoAspectMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Format d'image", style = MaterialTheme.typography.titleLarge, color = SilverCrisp, fontWeight = FontWeight.Bold)
            Text("Choisissez comment adapter la vidéo à votre écran.", style = MaterialTheme.typography.bodySmall, color = SilverText)
            VideoAspectMode.entries.forEach { mode ->
                val selected = mode == currentMode
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) RoyalBluePrimary.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = if (selected) SoftGold else SilverCrisp)
                    if (selected) Text("✓", color = SoftGold, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun zapDigitFromKeyCode(keyCode: Int): Char? = when (keyCode) {
    AndroidKeyEvent.KEYCODE_0, AndroidKeyEvent.KEYCODE_NUMPAD_0 -> '0'
    AndroidKeyEvent.KEYCODE_1, AndroidKeyEvent.KEYCODE_NUMPAD_1 -> '1'
    AndroidKeyEvent.KEYCODE_2, AndroidKeyEvent.KEYCODE_NUMPAD_2 -> '2'
    AndroidKeyEvent.KEYCODE_3, AndroidKeyEvent.KEYCODE_NUMPAD_3 -> '3'
    AndroidKeyEvent.KEYCODE_4, AndroidKeyEvent.KEYCODE_NUMPAD_4 -> '4'
    AndroidKeyEvent.KEYCODE_5, AndroidKeyEvent.KEYCODE_NUMPAD_5 -> '5'
    AndroidKeyEvent.KEYCODE_6, AndroidKeyEvent.KEYCODE_NUMPAD_6 -> '6'
    AndroidKeyEvent.KEYCODE_7, AndroidKeyEvent.KEYCODE_NUMPAD_7 -> '7'
    AndroidKeyEvent.KEYCODE_8, AndroidKeyEvent.KEYCODE_NUMPAD_8 -> '8'
    AndroidKeyEvent.KEYCODE_9, AndroidKeyEvent.KEYCODE_NUMPAD_9 -> '9'
    else -> null
}

private fun VideoAspectMode.toResizeMode(): Int = when (this) {
    VideoAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}

private fun PlayerSleepTimerSheet(
    remainingMinutes: Int,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = RoyalCanvas,
        contentColor = SilverCrisp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (remainingMinutes > 0) "مؤقت النوم (متبقٍ $remainingMinutes دقيقة)" else "مؤقت النوم التلقائي",
                style = MaterialTheme.typography.titleLarge,
                color = SoftGold,
                fontWeight = FontWeight.Bold
            )
            listOf(0 to "إيقاف المؤقت", 15 to "15 دقيقة", 30 to "30 دقيقة", 60 to "60 دقيقة", 90 to "90 دقيقة").forEach { (mins, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectMinutes(mins) }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = SilverCrisp)
                    if (mins == 0 && remainingMinutes == 0) {
                        Text("✓", color = SkyBlueBright, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackSelectorSheet(
    type: TrackSheetType,
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    videoTracks: List<TrackOption>,
    programInfo: String,
    onSelectTrack: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = RoyalCanvas,
        contentColor = SilverCrisp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val title = when (type) {
                TrackSheetType.AUDIO -> "Pistes Audio"
                TrackSheetType.SUBTITLES -> "Sous-titres"
                TrackSheetType.QUALITY -> "Qualité Vidéo"
                TrackSheetType.INFO -> "Informations du Programme"
                else -> "Options"
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
            when (type) {
                TrackSheetType.INFO -> {
                    Text(programInfo, style = MaterialTheme.typography.bodyLarge, color = SilverText)
                }
                TrackSheetType.AUDIO -> {
                    if (audioTracks.isEmpty()) Text("Piste audio par défaut du flux", color = SilverText)
                    audioTracks.forEach { opt ->
                        TrackRow(opt, onClick = { onSelectTrack(opt) })
                    }
                }
                TrackSheetType.SUBTITLES -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDisableSubtitles() }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Désactiver les sous-titres", color = SkyBlueBright)
                    }
                    if (subtitleTracks.isEmpty()) Text("Aucun sous-titre détecté dans ce flux", color = SilverText)
                    subtitleTracks.forEach { opt ->
                        TrackRow(opt, onClick = { onSelectTrack(opt) })
                    }
                }
                TrackSheetType.QUALITY -> {
                    if (videoTracks.isEmpty()) Text("Qualité adaptative automatique", color = SilverText)
                    videoTracks.forEach { opt ->
                        TrackRow(opt, onClick = { onSelectTrack(opt) })
                    }
                }
                else -> Unit
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TrackRow(option: TrackOption, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = option.isSelected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = SkyBlueGlow, unselectedColor = SilverMuted)
        )
        Spacer(Modifier.width(8.dp))
        Text(option.label, style = MaterialTheme.typography.bodyLarge, color = SilverCrisp)
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
