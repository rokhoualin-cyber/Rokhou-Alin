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
import androidx.media3.ui.PlayerView
import com.example.data.prefs.AudioLangPref
import com.example.data.prefs.SubtitleLangPref
import com.example.data.prefs.VideoQualityPref
import com.example.ui.theme.CinemaNoir
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleGold
import kotlinx.coroutines.delay

private enum class TrackSheetType { AUDIO, SUBTITLES, QUALITY, INFO }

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
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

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
    var reconnectAttemptedForUrl by remember(request.streamUrl) { mutableStateOf(false) }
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
        reconnectAttemptedForUrl = false
        httpFactory.setUserAgent(initialUserAgent)
        exoPlayer.stop()
        exoPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(streamCandidates.first()))
        if (request.resumePositionMs > 2_000L && request.mediaType != "LIVE") {
            exoPlayer.seekTo(request.resumePositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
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
                if (Media3Diagnostics.shouldRetryWithFallbackUserAgent(error) &&
                    request.allowUserAgentFallback &&
                    uaFallbackIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex
                ) {
                    uaFallbackIndex += 1
                    httpFactory.setUserAgent(PLAYER_FALLBACK_USER_AGENTS[uaFallbackIndex])
                    isBuffering = true
                    exoPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(activeUrl))
                    exoPlayer.prepare()
                    exoPlayer.play()
                    return
                }
                if (Media3Diagnostics.shouldRetryWithStreamOrUserAgentFallback(error)) {
                    if (candidateIndex < streamCandidates.lastIndex) {
                        candidateIndex += 1
                        uaFallbackIndex = 0
                        httpFactory.setUserAgent(initialUserAgent)
                        isBuffering = true
                        exoPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(streamCandidates[candidateIndex]))
                        exoPlayer.prepare()
                        exoPlayer.play()
                        return
                    }
                    if (request.allowUserAgentFallback && uaFallbackIndex < PLAYER_FALLBACK_USER_AGENTS.lastIndex) {
                        uaFallbackIndex += 1
                        httpFactory.setUserAgent(PLAYER_FALLBACK_USER_AGENTS[uaFallbackIndex])
                        isBuffering = true
                        exoPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(activeUrl))
                        exoPlayer.prepare()
                        exoPlayer.play()
                        return
                    }
                }
                if (autoReconnect && !reconnectAttemptedForUrl) {
                    reconnectAttemptedForUrl = true
                    isBuffering = true
                    exoPlayer.prepare()
                    exoPlayer.play()
                } else {
                    isBuffering = false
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    controlsVisible = true
                    when (ev.key) {
                        Key.Spacebar, Key.MediaPlayPause, Key.DirectionCenter -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            true
                        }
                        Key.DirectionLeft -> {
                            if (request.mediaType == "LIVE" && hasPreviousChannel) onPreviousChannel()
                            else exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            true
                        }
                        Key.DirectionRight -> {
                            if (request.mediaType == "LIVE" && hasNextChannel) onNextChannel()
                            else exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                            true
                        }
                        else -> false
                    }
                } else false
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
                    player = exoPlayer
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                color = CrimsonGlow,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (errorMessage != null) {
            Surface(
                color = CinemaObsidian.copy(alpha = 0.94f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .border(1.dp, CrimsonGlow.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Erreur de lecture", style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                    Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = SilverText)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                errorMessage = null
                                isBuffering = true
                                candidateIndex = 0
                                uaFallbackIndex = 0
                                reconnectAttemptedForUrl = false
                                httpFactory.setUserAgent(initialUserAgent)
                                exoPlayer.setMediaItem(Media3Diagnostics.buildMediaItem(streamCandidates.first()))
                                exoPlayer.prepare()
                                exoPlayer.play()
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Reconnecter")
                        }
                        Button(
                            onClick = onBack,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaSurfaceElevated, contentColor = SilverCrisp)
                        ) {
                            Text("Retour")
                        }
                    }
                }
            }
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
                                CinemaNoir.copy(alpha = 0.88f),
                                Color.Transparent,
                                CinemaNoir.copy(alpha = 0.92f)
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
                                .background(CinemaSurfaceElevated.copy(alpha = 0.82f))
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

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { activeSheet = TrackSheetType.AUDIO }) {
                            Icon(Icons.Default.Audiotrack, contentDescription = "Audio", tint = SilverCrisp)
                        }
                        IconButton(onClick = { activeSheet = TrackSheetType.SUBTITLES }) {
                            Icon(Icons.Default.ClosedCaption, contentDescription = "Sous-titres", tint = SilverCrisp)
                        }
                        IconButton(onClick = { activeSheet = TrackSheetType.QUALITY }) {
                            Icon(Icons.Default.HighQuality, contentDescription = "Qualité", tint = SubtleGold)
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
                                .background(CinemaSurfaceElevated.copy(alpha = 0.85f))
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
                                .background(CinemaSurfaceElevated.copy(alpha = 0.85f))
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
                            .background(CrimsonDeep)
                            .border(1.5.dp, SubtleGold.copy(alpha = 0.75f), CircleShape)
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
                            .background(CinemaSurfaceElevated.copy(alpha = 0.85f))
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
                                .background(CinemaSurfaceElevated.copy(alpha = 0.85f))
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
                                .background(CinemaSurfaceElevated.copy(alpha = 0.85f))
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
                                    activeTrackColor = CrimsonDeep,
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
                                Surface(color = CrimsonDeep, shape = RoundedCornerShape(50)) {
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
                                    activeTrackColor = CrimsonGlow,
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
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaSurfaceElevated, contentColor = SilverCrisp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reconnecter")
                            }
                            if (hasNextEpisode) {
                                Button(
                                    onClick = onNextEpisode,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonDeep, contentColor = SilverCrisp)
                                ) {
                                    Text("Épisode suivant", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeSheet != null) {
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
        containerColor = CinemaObsidian,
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
                        Text("Désactiver les sous-titres", color = CrimsonGlow)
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
            colors = RadioButtonDefaults.colors(selectedColor = CrimsonGlow, unselectedColor = SilverMuted)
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
