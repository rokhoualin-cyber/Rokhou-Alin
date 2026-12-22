package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.metadata.icy.IcyHeaders
import androidx.media3.extractor.metadata.icy.IcyInfo
import com.example.MainActivity
import com.example.R
import com.example.data.local.RadioStationEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RadioPlaybackState(
    val activeStation: RadioStationEntity? = null,
    val queue: List<RadioStationEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val volume: Float = 1f,
    val nowPlayingTitle: String = "",
    val errorMessage: String? = null
)

/**
 * Shared singleton controller backed by a foreground Media3 ExoPlayer Service
 * so radio streams keep playing cleanly across app screens and in the background.
 */
object RadioPlaybackController {
    private val _state = MutableStateFlow(RadioPlaybackState())
    val state: StateFlow<RadioPlaybackState> = _state.asStateFlow()

    internal var serviceRef: RadioPlaybackService? = null

    fun playStation(
        context: Context,
        station: RadioStationEntity,
        queue: List<RadioStationEntity> = emptyList()
    ) {
        val nextQueue = if (queue.isNotEmpty()) queue else listOf(station)
        _state.value = _state.value.copy(
            activeStation = station,
            queue = nextQueue,
            isBuffering = true,
            nowPlayingTitle = "",
            errorMessage = null
        )
        val intent = Intent(context, RadioPlaybackService::class.java).apply {
            action = RadioPlaybackService.ACTION_PLAY
            putExtra(RadioPlaybackService.EXTRA_ID, station.id)
            putExtra(RadioPlaybackService.EXTRA_NAME, station.name)
            putExtra(RadioPlaybackService.EXTRA_URL, station.streamUrl)
            putExtra(RadioPlaybackService.EXTRA_CATEGORY, station.category)
            putExtra(RadioPlaybackService.EXTRA_COUNTRY, station.country)
            putExtra(RadioPlaybackService.EXTRA_IS_QURAN, station.isQuranRadio)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun togglePlayPause(context: Context) {
        val srv = serviceRef
        if (srv != null) {
            srv.togglePlayPause()
        } else {
            val st = _state.value.activeStation ?: return
            playStation(context, st, _state.value.queue)
        }
    }

    fun nextStation(context: Context) {
        val s = _state.value
        val cur = s.activeStation ?: return
        if (s.queue.size <= 1) return
        val idx = s.queue.indexOfFirst { it.id == cur.id }
        val next = s.queue[(idx + 1).mod(s.queue.size)]
        playStation(context, next, s.queue)
    }

    fun previousStation(context: Context) {
        val s = _state.value
        val cur = s.activeStation ?: return
        if (s.queue.size <= 1) return
        val idx = s.queue.indexOfFirst { it.id == cur.id }
        val prev = s.queue[(idx - 1 + s.queue.size).mod(s.queue.size)]
        playStation(context, prev, s.queue)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.value = _state.value.copy(volume = clamped)
        serviceRef?.applyVolume(clamped)
    }

    fun stop(context: Context) {
        val intent = Intent(context, RadioPlaybackService::class.java).apply {
            action = RadioPlaybackService.ACTION_STOP
        }
        runCatching { context.stopService(intent) }
        _state.value = RadioPlaybackState(volume = _state.value.volume)
    }

    internal fun updateState(transform: (RadioPlaybackState) -> RadioPlaybackState) {
        _state.value = transform(_state.value)
    }
}

class RadioPlaybackService : Service() {

    private var player: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        RadioPlaybackController.serviceRef = this
        ensureNotificationChannel()
        player = runCatching {
            ExoPlayer.Builder(this).build().apply {
                volume = RadioPlaybackController.state.value.volume
                addListener(playerListener)
            }
        }.getOrNull()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            RadioPlaybackController.updateState {
                it.copy(isPlaying = isPlaying, isBuffering = false)
            }
            refreshNotification()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            RadioPlaybackController.updateState { it.copy(isBuffering = buffering) }
            refreshNotification()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val metaTitle = mediaMetadata.title?.toString()?.trim().orEmpty()
            if (metaTitle.isNotBlank()) {
                RadioPlaybackController.updateState { it.copy(nowPlayingTitle = metaTitle) }
                refreshNotification()
            }
        }

        override fun onMetadata(metadata: Metadata) {
            for (i in 0 until metadata.length()) {
                when (val entry = metadata[i]) {
                    is IcyInfo -> {
                        val title = entry.title?.trim().orEmpty()
                        if (title.isNotBlank()) {
                            RadioPlaybackController.updateState { it.copy(nowPlayingTitle = title) }
                            refreshNotification()
                        }
                    }
                    is IcyHeaders -> {
                        val name = entry.name?.trim().orEmpty()
                        if (name.isNotBlank() && RadioPlaybackController.state.value.nowPlayingTitle.isBlank()) {
                            RadioPlaybackController.updateState { it.copy(nowPlayingTitle = name) }
                            refreshNotification()
                        }
                    }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            RadioPlaybackController.updateState {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "تعذر تشغيل البث الصوتي (${error.errorCodeName}) — جرّب محطة أخرى."
                )
            }
            refreshNotification()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val id = intent.getStringExtra(EXTRA_ID).orEmpty()
                val name = intent.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { "راديو مباشر" }
                val url = intent.getStringExtra(EXTRA_URL).orEmpty()
                val category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty()
                val country = intent.getStringExtra(EXTRA_COUNTRY).orEmpty()
                val isQuran = intent.getBooleanExtra(EXTRA_IS_QURAN, false)
                if (url.isNotBlank()) {
                    val entity = RadioStationEntity(
                        id = id,
                        name = name,
                        streamUrl = url,
                        country = country,
                        category = category,
                        isQuranRadio = isQuran
                    )
                    RadioPlaybackController.updateState {
                        it.copy(
                            activeStation = entity,
                            isBuffering = true,
                            errorMessage = null,
                            nowPlayingTitle = ""
                        )
                    }
                    startAsForeground(buildNotification())
                    player?.let { p ->
                        p.stop()
                        p.setMediaItem(MediaItem.fromUri(url))
                        p.prepare()
                        p.play()
                    }
                }
            }
            ACTION_TOGGLE_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> RadioPlaybackController.nextStation(this)
            ACTION_PREV -> RadioPlaybackController.previousStation(this)
            ACTION_STOP -> {
                player?.stop()
                RadioPlaybackController.updateState { RadioPlaybackState(volume = it.volume) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    fun togglePlayPause() {
        val p = player ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            p.play()
        }
    }

    fun applyVolume(volume: Float) {
        player?.volume = volume.coerceIn(0f, 1f)
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun refreshNotification() {
        if (RadioPlaybackController.state.value.activeStation != null) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val st = RadioPlaybackController.state.value
        val title = st.activeStation?.name ?: "ROKHOU الراديو المباشر"
        val subtitle = when {
            !st.errorMessage.isNullOrBlank() -> st.errorMessage
            st.nowPlayingTitle.isNotBlank() -> st.nowPlayingTitle
            st.isBuffering -> "جاري الاتصال بالبث..."
            st.isPlaying -> "بث صوتي مباشر في الخلفية"
            else -> "متوقف مؤقتاً"
        }

        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = serviceActionIntent(ACTION_PREV, 1)
        val toggleIntent = serviceActionIntent(ACTION_TOGGLE_PLAY_PAUSE, 2)
        val nextIntent = serviceActionIntent(ACTION_NEXT, 3)
        val stopIntent = serviceActionIntent(ACTION_STOP, 4)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openAppIntent)
            .setOngoing(st.isPlaying || st.isBuffering)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "السابق", prevIntent)
            .addAction(
                if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (st.isPlaying) "إيقاف مؤقت" else "تشغيل",
                toggleIntent
            )
            .addAction(android.R.drawable.ic_media_next, "التالي", nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف", stopIntent)
            .build()
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, RadioPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "راديو ROKHOU في الخلفية",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "عناصر تحكم تشغيل الراديو المباشر في الخلفية"
            }
            nm.createNotificationChannel(ch)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        RadioPlaybackController.serviceRef = null
        player?.removeListener(playerListener)
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "rokhou_radio_playback"
        const val NOTIFICATION_ID = 4108
        const val ACTION_PLAY = "com.example.radio.ACTION_PLAY"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.radio.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.example.radio.ACTION_NEXT"
        const val ACTION_PREV = "com.example.radio.ACTION_PREV"
        const val ACTION_STOP = "com.example.radio.ACTION_STOP"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_URL = "extra_url"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_COUNTRY = "extra_country"
        const val EXTRA_IS_QURAN = "extra_is_quran"
    }
}
