package com.example.domain.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.diagnostics.StudioErrorLogger

/**
 * Manages Android Audio Focus & ACTION_AUDIO_BECOMING_NOISY (headphone disconnect)
 * cleanly across API 24-37+ so calls, alarms, or unplugged headsets pause playback cleanly.
 */
class AudioFocusBridge(
    private val context: Context,
    private val onPauseRequested: () -> Unit,
    private val onDuckChange: (Boolean) -> Unit = {},
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var receiverRegistered = false
    private var hasFocus = false
    private var isDucked = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                StudioErrorLogger.info("AudioFocus", "Sortie audio débranchée (becoming noisy) — lecture mise en pause.")
                onPauseRequested()
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasFocus = false
                if (isDucked) {
                    isDucked = false
                    onDuckChange(false)
                }
                StudioErrorLogger.info("AudioFocus", "Perte de focus audio (code=$change) — arrêt lecture.")
                onPauseRequested()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                isDucked = true
                StudioErrorLogger.info("AudioFocus", "Notification audio temporaire — attenuation douce (ducking).")
                onDuckChange(true)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                if (isDucked) {
                    isDucked = false
                    onDuckChange(false)
                }
            }
        }
    }

    /** Exposed for unit testing focus transitions without requiring a physical AudioManager. */
    internal fun handleFocusChangeForTest(change: Int) {
        focusListener.onAudioFocusChange(change)
    }

    fun requestFocusAndRegister(): Boolean {
        registerNoisyReceiverIfNeeded()
        val mgr = audioManager ?: return true
        return runCatching {
            val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(focusListener)
                    .build()
                focusRequest = req
                mgr.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                mgr.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
            }
            hasFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            hasFocus
        }.onFailure {
            StudioErrorLogger.warn("AudioFocus", "Impossible de demander le focus audio", it)
        }.getOrDefault(true)
    }

    fun abandonFocusAndUnregister() {
        unregisterNoisyReceiverSafely()
        if (isDucked) {
            isDucked = false
            onDuckChange(false)
        }
        val mgr = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { mgr.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                mgr.abandonAudioFocus(focusListener)
            }
            hasFocus = false
        }
    }

    private fun registerNoisyReceiverIfNeeded() {
        if (receiverRegistered) return
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            ContextCompat.registerReceiver(
                context,
                noisyReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }.onFailure {
            StudioErrorLogger.warn("AudioFocus", "Enregistrement RECEIVER becoming noisy ignoré", it)
        }
    }

    private fun unregisterNoisyReceiverSafely() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(noisyReceiver) }
        receiverRegistered = false
    }
}
