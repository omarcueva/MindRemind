package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.NotificationPlaybackService
import com.example.audio.ProgressiveAudioPlayer
import com.example.data.AudioSourceType
import com.example.data.ConfigRepository
import com.example.data.PlaybackProgress
import com.example.data.PulseConfig
import com.example.scheduler.PulseScheduler
import com.example.scheduler.TimeWindowCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class PulseUiState(
    val config: PulseConfig = PulseConfig(),
    val playback: PlaybackProgress = PlaybackProgress(),
    val nowMillis: Long = System.currentTimeMillis(),
    val canScheduleExactAlarms: Boolean = true,
    val isDeviceMediaMuted: Boolean = false
) {
    val isInsideActiveWindow: Boolean
        get() = TimeWindowCalculator.isWithinWindow(
            epochMillis = nowMillis,
            startMinuteOfDay = config.windowStartMinutesOfDay,
            endMinuteOfDay = config.windowEndMinutesOfDay
        )
}

class PulseViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = ConfigRepository(appContext)
    private val scheduler = PulseScheduler(appContext)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())
    private val exactAlarmAllowedFlow = MutableStateFlow(scheduler.canScheduleExactAlarms())
    private val mediaMutedFlow = MutableStateFlow(checkMediaMuted())

    val uiState: StateFlow<PulseUiState> = combine(
        repository.configFlow,
        ProgressiveAudioPlayer.progress,
        nowMillisFlow,
        exactAlarmAllowedFlow,
        mediaMutedFlow
    ) { config, playback, now, exactAllowed, mediaMuted ->
        PulseUiState(
            config = config,
            playback = playback,
            nowMillis = now,
            canScheduleExactAlarms = exactAllowed,
            isDeviceMediaMuted = mediaMuted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PulseUiState(
            canScheduleExactAlarms = scheduler.canScheduleExactAlarms(),
            isDeviceMediaMuted = checkMediaMuted()
        )
    )

    init {
        viewModelScope.launch {
            while (true) {
                nowMillisFlow.value = System.currentTimeMillis()
                mediaMutedFlow.value = checkMediaMuted()
                delay(1_000L)
            }
        }
    }

    fun refreshSystemStatus() {
        exactAlarmAllowedFlow.value = scheduler.canScheduleExactAlarms()
        mediaMutedFlow.value = checkMediaMuted()
        nowMillisFlow.value = System.currentTimeMillis()
    }

    fun toggleSchedule() {
        viewModelScope.launch {
            val current = repository.getConfig()
            if (current.isEnabled) {
                scheduler.cancel()
            } else {
                scheduler.scheduleNext(current)
            }
            refreshSystemStatus()
        }
    }

    fun updateFrequencyBounds(minMinutes: Int, maxMinutes: Int) {
        viewModelScope.launch {
            repository.updateFrequencyBounds(minMinutes, maxMinutes)
            val updated = repository.getConfig()
            if (updated.isEnabled) {
                scheduler.scheduleNext(updated)
            }
        }
    }

    fun updateTimeWindow(startMinutesOfDay: Int, endMinutesOfDay: Int) {
        viewModelScope.launch {
            repository.updateTimeWindow(startMinutesOfDay, endMinutesOfDay)
            val updated = repository.getConfig()
            if (updated.isEnabled) {
                scheduler.scheduleNext(updated)
            }
        }
    }

    fun selectAudioSource(sourceType: AudioSourceType) {
        viewModelScope.launch {
            repository.updateAudioSource(sourceType = sourceType)
        }
    }

    fun onCustomAudioPicked(uri: Uri) {
        viewModelScope.launch {
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers don't support persistable grants; continue with transient URI
            }
            val displayName = resolveDisplayName(uri) ?: "Custom Audio File"
            repository.updateAudioSource(
                sourceType = AudioSourceType.CUSTOM_FILE,
                customUri = uri.toString(),
                customName = displayName
            )
        }
    }

    fun updateEnvelope(
        rampSeconds: Int,
        maxVolumePercent: Int,
        playDurationSeconds: Int
    ) {
        viewModelScope.launch {
            repository.updateEnvelope(
                rampSeconds = rampSeconds,
                maxVolumePercent = maxVolumePercent,
                playDurationSeconds = playDurationSeconds
            )
        }
    }

    fun testSoundNow() {
        val current = uiState.value.config
        NotificationPlaybackService.startPlayback(
            context = appContext,
            config = current,
            isTest = true
        )
    }

    fun stopSoundNow() {
        NotificationPlaybackService.stopPlayback(appContext)
    }

    private fun checkMediaMuted(): Boolean {
        val am = audioManager ?: return false
        return am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
                }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
