package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.R
import com.example.data.AudioSourceType
import com.example.data.PlaybackProgress
import com.example.data.PulseConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ProgressiveAudioPlayer {

    private const val TAG = "ProgressiveAudioPlayer"
    private const val STEP_INTERVAL_MS = 50L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var rampJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var audioManager: AudioManager? = null

    fun start(
        context: Context,
        config: PulseConfig,
        isTestPreview: Boolean,
        onCompleted: () -> Unit
    ) {
        stopInternal(resetNotice = false)

        val appContext = context.applicationContext
        audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        requestAudioFocus()

        val totalSeconds = config.playDurationSeconds.coerceAtLeast(1)
        val totalMillis = totalSeconds * 1000L
        val targetMaxGain = config.maxVolumePercent.coerceIn(0, 100) / 100f

        rampJob = scope.launch {
            var fallbackNotice: String? = null
            val player = withContext(Dispatchers.IO) {
                createPreparedPlayer(appContext, config) { notice ->
                    fallbackNotice = notice
                }
            }

            if (player == null) {
                _progress.value = PlaybackProgress(
                    isPlaying = false,
                    statusNotice = "Unable to initialize audio playback."
                )
                abandonAudioFocus()
                onCompleted()
                return@launch
            }

            mediaPlayer = player
            try {
                player.setVolume(0f, 0f)
                player.isLooping = true
                player.start()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start MediaPlayer", e)
                releasePlayer()
                abandonAudioFocus()
                _progress.value = PlaybackProgress(
                    isPlaying = false,
                    statusNotice = "Playback error: ${e.localizedMessage ?: "unknown"}"
                )
                onCompleted()
                return@launch
            }

            val startTimeMs = System.currentTimeMillis()
            _progress.value = PlaybackProgress(
                isPlaying = true,
                isTestPreview = isTestPreview,
                elapsedMillis = 0L,
                totalMillis = totalMillis,
                currentGain = 0f,
                targetMaxGain = targetMaxGain,
                statusNotice = fallbackNotice
            )

            while (isActive) {
                val elapsed = System.currentTimeMillis() - startTimeMs
                if (elapsed >= totalMillis) {
                    break
                }
                val gain = VolumeCurve.computeGain(
                    elapsedMillis = elapsed,
                    rampDurationSeconds = config.effectiveRampSeconds,
                    maxVolumePercent = config.maxVolumePercent,
                    totalDurationSeconds = totalSeconds
                )
                try {
                    mediaPlayer?.setVolume(gain, gain)
                } catch (_: IllegalStateException) {
                    break
                }
                _progress.value = PlaybackProgress(
                    isPlaying = true,
                    isTestPreview = isTestPreview,
                    elapsedMillis = elapsed,
                    totalMillis = totalMillis,
                    currentGain = gain,
                    targetMaxGain = targetMaxGain,
                    statusNotice = fallbackNotice
                )
                delay(STEP_INTERVAL_MS)
            }

            stopInternal(resetNotice = false)
            onCompleted()
        }
    }

    fun stop() {
        stopInternal(resetNotice = true)
    }

    private fun stopInternal(resetNotice: Boolean) {
        rampJob?.cancel()
        rampJob = null
        releasePlayer()
        abandonAudioFocus()
        val preservedNotice = if (resetNotice) null else _progress.value.statusNotice
        _progress.value = PlaybackProgress(
            isPlaying = false,
            isTestPreview = false,
            elapsedMillis = 0L,
            totalMillis = 0L,
            currentGain = 0f,
            targetMaxGain = _progress.value.targetMaxGain,
            statusNotice = preservedNotice
        )
    }

    private fun createPreparedPlayer(
        context: Context,
        config: PulseConfig,
        onFallbackNotice: (String) -> Unit
    ): MediaPlayer? {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val targetUri: Uri? = when (config.audioSourceType) {
            AudioSourceType.BUILTIN_CHIME -> null
            AudioSourceType.SYSTEM_DEFAULT ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            AudioSourceType.CUSTOM_FILE ->
                config.customAudioUri?.let { Uri.parse(it) }
        }

        if (targetUri != null) {
            try {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(context, targetUri)
                    prepare()
                }
                return mp
            } catch (e: Exception) {
                Log.w(TAG, "Selected audio failed, falling back to built-in chime", e)
                onFallbackNotice("Audio file unavailable; using built-in gentle chime.")
            }
        }

        return try {
            val afd = context.resources.openRawResourceFd(R.raw.gentle_chime)
            MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                prepare()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open built-in gentle_chime", e)
            null
        }
    }

    private fun releasePlayer() {
        mediaPlayer?.let { mp ->
            try {
                if (mp.isPlaying) {
                    mp.stop()
                }
            } catch (_: Exception) {
            }
            try {
                mp.release()
            } catch (_: Exception) {
            }
        }
        mediaPlayer = null
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }
}
