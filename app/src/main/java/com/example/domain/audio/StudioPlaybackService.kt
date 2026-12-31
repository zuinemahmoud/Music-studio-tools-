package com.example.domain.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared coordinator bridging [MainViewModel], [DspAudioEngine], and [StudioPlaybackService]
 * so lockscreen MediaSession buttons and background notification controls operate directly on the live DSP session.
 */
object StudioPlaybackCoordinator {
    interface TransportCallbacks {
        fun onMediaPlay()
        fun onMediaPause()
        fun onMediaStop()
        fun onMediaNextPattern()
        fun onMediaPrevPattern()
    }

    data class NowPlayingMeta(
        val title: String = "Melody Lab Studio",
        val subtitle: String = "124 BPM",
        val isPlaying: Boolean = false,
        val activeSlotLabel: String = "A",
    )

    @Volatile
    var callbacks: TransportCallbacks? = null

    private val _meta = MutableStateFlow(NowPlayingMeta())
    val meta: StateFlow<NowPlayingMeta> = _meta.asStateFlow()

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    fun updateMetadata(title: String, genre: String, bpm: Int, slotLabel: String, isPlaying: Boolean) {
        _meta.value = NowPlayingMeta(
            title = title.ifBlank { "Melody Lab Studio" },
            subtitle = "$genre • $bpm BPM • Pattern $slotLabel",
            isPlaying = isPlaying,
            activeSlotLabel = slotLabel,
        )
    }

    fun markServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    fun startOrUpdateForeground(context: Context) {
        val intent = Intent(context, StudioPlaybackService::class.java).apply {
            action = StudioPlaybackService.ACTION_SYNC
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }

    fun stopForeground(context: Context) {
        runCatching {
            val intent = Intent(context, StudioPlaybackService::class.java).apply {
                action = StudioPlaybackService.ACTION_STOP
            }
            context.startService(intent)
        }
    }
}

/**
 * Foreground MediaPlayback Service with native [MediaSession] and Lockscreen [Notification.MediaStyle]
 * controls (Play/Pause, Next Pattern, Stop) compliant with Android 14+ foregroundServiceType="mediaPlayback".
 */
class StudioPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "melody_lab_playback_channel"
        const val NOTIFICATION_ID = 2604
        const val ACTION_SYNC = "com.example.action.PLAYBACK_SYNC"
        const val ACTION_TOGGLE_PLAY = "com.example.action.PLAYBACK_TOGGLE"
        const val ACTION_NEXT_PATTERN = "com.example.action.PLAYBACK_NEXT_PATTERN"
        const val ACTION_PREV_PATTERN = "com.example.action.PLAYBACK_PREV_PATTERN"
        const val ACTION_STOP = "com.example.action.PLAYBACK_STOP"
    }

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        initMediaSession()
        StudioPlaybackCoordinator.markServiceRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> {
                if (StudioPlaybackCoordinator.meta.value.isPlaying) {
                    StudioPlaybackCoordinator.callbacks?.onMediaPause()
                } else {
                    StudioPlaybackCoordinator.callbacks?.onMediaPlay()
                }
            }
            ACTION_NEXT_PATTERN -> StudioPlaybackCoordinator.callbacks?.onMediaNextPattern()
            ACTION_PREV_PATTERN -> StudioPlaybackCoordinator.callbacks?.onMediaPrevPattern()
            ACTION_STOP -> {
                StudioPlaybackCoordinator.callbacks?.onMediaStop()
                stopSelfCleanly()
                return START_NOT_STICKY
            }
        }
        publishNotificationAndSession()
        return START_STICKY
    }

    override fun onDestroy() {
        StudioPlaybackCoordinator.markServiceRunning(false)
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Melody Lab Playback",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Contrôles de lecture studio et écran de verrouillage"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun initMediaSession() {
        val session = MediaSession(this, "MelodyLabStudioSession")
        session.setCallback(
            object : MediaSession.Callback() {
                override fun onPlay() {
                    StudioPlaybackCoordinator.callbacks?.onMediaPlay()
                    publishNotificationAndSession()
                }

                override fun onPause() {
                    StudioPlaybackCoordinator.callbacks?.onMediaPause()
                    publishNotificationAndSession()
                }

                override fun onStop() {
                    StudioPlaybackCoordinator.callbacks?.onMediaStop()
                    stopSelfCleanly()
                }

                override fun onSkipToNext() {
                    StudioPlaybackCoordinator.callbacks?.onMediaNextPattern()
                    publishNotificationAndSession()
                }

                override fun onSkipToPrevious() {
                    StudioPlaybackCoordinator.callbacks?.onMediaPrevPattern()
                    publishNotificationAndSession()
                }
            }
        )
        session.isActive = true
        mediaSession = session
    }

    private fun publishNotificationAndSession() {
        val meta = StudioPlaybackCoordinator.meta.value
        mediaSession?.let { session ->
            session.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, meta.title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, meta.subtitle)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "Melody Lab Studio")
                    .build()
            )
            val stateCode = if (meta.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_STOP or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS
            session.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(actions)
                    .setState(stateCode, 0L, if (meta.isPlaying) 1.0f else 0f)
                    .build()
            )
        }

        val notification = buildNotification(meta)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildNotification(meta: StudioPlaybackCoordinator.NowPlayingMeta): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val prevIntent = servicePendingIntent(11, ACTION_PREV_PATTERN)
        val toggleIntent = servicePendingIntent(12, ACTION_TOGGLE_PLAY)
        val nextIntent = servicePendingIntent(13, ACTION_NEXT_PATTERN)
        val stopIntent = servicePendingIntent(14, ACTION_STOP)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(meta.title)
            .setContentText(meta.subtitle)
            .setContentIntent(openAppIntent)
            .setOngoing(meta.isPlaying)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_previous,
                    "Prev",
                    prevIntent,
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    if (meta.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    if (meta.isPlaying) "Pause" else "Play",
                    toggleIntent,
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_next,
                    "Next",
                    nextIntent,
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Stop",
                    stopIntent,
                ).build()
            )

        mediaSession?.sessionToken?.let { token ->
            builder.style = Notification.MediaStyle()
                .setMediaSession(token)
                .setShowActionsInCompactView(0, 1, 2)
        }

        return builder.build()
    }

    private fun servicePendingIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(this, StudioPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopSelfCleanly() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        StudioPlaybackCoordinator.markServiceRunning(false)
        stopSelf()
    }
}
