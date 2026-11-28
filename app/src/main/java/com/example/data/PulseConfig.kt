package com.example.data

import androidx.compose.runtime.Immutable

enum class AudioSourceType(val storageKey: String) {
    BUILTIN_CHIME("builtin_chime"),
    SYSTEM_DEFAULT("system_default"),
    CUSTOM_FILE("custom_file");

    companion object {
        fun fromKey(key: String?): AudioSourceType =
            entries.firstOrNull { it.storageKey == key } ?: BUILTIN_CHIME
    }
}

@Immutable
data class PulseConfig(
    val isEnabled: Boolean = false,
    val minIntervalMinutes: Int = 30,
    val maxIntervalMinutes: Int = 60,
    val windowStartMinutesOfDay: Int = 10 * 60, // 10:00 AM
    val windowEndMinutesOfDay: Int = 22 * 60,   // 10:00 PM
    val audioSourceType: AudioSourceType = AudioSourceType.BUILTIN_CHIME,
    val customAudioUri: String? = null,
    val customAudioName: String? = null,
    val rampDurationSeconds: Int = 10,
    val maxVolumePercent: Int = 80,
    val playDurationSeconds: Int = 20,
    val nextTriggerAtMillis: Long? = null,
    val lastTriggeredAtMillis: Long? = null,
    val triggerCount: Int = 0
) {
    val effectiveRampSeconds: Int
        get() = rampDurationSeconds.coerceIn(0, playDurationSeconds)

    companion object {
        const val MIN_INTERVAL_BOUND = 1
        const val MAX_INTERVAL_BOUND = 360
        const val MIN_RAMP_SECONDS = 0
        const val MAX_RAMP_SECONDS = 120
        const val MIN_VOLUME_PERCENT = 5
        const val MAX_VOLUME_PERCENT = 100
        const val MIN_PLAY_DURATION_SECONDS = 5
        const val MAX_PLAY_DURATION_SECONDS = 300
    }
}

@Immutable
data class PlaybackProgress(
    val isPlaying: Boolean = false,
    val isTestPreview: Boolean = false,
    val elapsedMillis: Long = 0L,
    val totalMillis: Long = 0L,
    val currentGain: Float = 0f,
    val targetMaxGain: Float = 0.8f,
    val statusNotice: String? = null
)
