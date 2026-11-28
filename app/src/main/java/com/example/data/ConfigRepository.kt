package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "pulsebell_settings")

class ConfigRepository(private val context: Context) {

    private object Keys {
        val IS_ENABLED = booleanPreferencesKey("is_enabled")
        val MIN_INTERVAL_MIN = intPreferencesKey("min_interval_minutes")
        val MAX_INTERVAL_MIN = intPreferencesKey("max_interval_minutes")
        val WINDOW_START_MIN = intPreferencesKey("window_start_minutes")
        val WINDOW_END_MIN = intPreferencesKey("window_end_minutes")
        val AUDIO_SOURCE_TYPE = stringPreferencesKey("audio_source_type")
        val CUSTOM_AUDIO_URI = stringPreferencesKey("custom_audio_uri")
        val CUSTOM_AUDIO_NAME = stringPreferencesKey("custom_audio_name")
        val RAMP_SECONDS = intPreferencesKey("ramp_duration_seconds")
        val MAX_VOLUME_PERCENT = intPreferencesKey("max_volume_percent")
        val PLAY_DURATION_SECONDS = intPreferencesKey("play_duration_seconds")
        val NEXT_TRIGGER_AT = longPreferencesKey("next_trigger_at_millis")
        val LAST_TRIGGERED_AT = longPreferencesKey("last_triggered_at_millis")
        val TRIGGER_COUNT = intPreferencesKey("trigger_count")
    }

    val configFlow: Flow<PulseConfig> = context.pulseDataStore.data.map { prefs ->
        val minInt = (prefs[Keys.MIN_INTERVAL_MIN] ?: 30)
            .coerceIn(PulseConfig.MIN_INTERVAL_BOUND, PulseConfig.MAX_INTERVAL_BOUND)
        val maxInt = (prefs[Keys.MAX_INTERVAL_MIN] ?: 60)
            .coerceIn(minInt, PulseConfig.MAX_INTERVAL_BOUND)
        val playDur = (prefs[Keys.PLAY_DURATION_SECONDS] ?: 20)
            .coerceIn(PulseConfig.MIN_PLAY_DURATION_SECONDS, PulseConfig.MAX_PLAY_DURATION_SECONDS)
        val rampDur = (prefs[Keys.RAMP_SECONDS] ?: 10)
            .coerceIn(PulseConfig.MIN_RAMP_SECONDS, PulseConfig.MAX_RAMP_SECONDS)

        PulseConfig(
            isEnabled = prefs[Keys.IS_ENABLED] ?: false,
            minIntervalMinutes = minInt,
            maxIntervalMinutes = maxInt,
            windowStartMinutesOfDay = (prefs[Keys.WINDOW_START_MIN] ?: (10 * 60)).coerceIn(0, 1439),
            windowEndMinutesOfDay = (prefs[Keys.WINDOW_END_MIN] ?: (22 * 60)).coerceIn(0, 1439),
            audioSourceType = AudioSourceType.fromKey(prefs[Keys.AUDIO_SOURCE_TYPE]),
            customAudioUri = prefs[Keys.CUSTOM_AUDIO_URI],
            customAudioName = prefs[Keys.CUSTOM_AUDIO_NAME],
            rampDurationSeconds = rampDur,
            maxVolumePercent = (prefs[Keys.MAX_VOLUME_PERCENT] ?: 80)
                .coerceIn(PulseConfig.MIN_VOLUME_PERCENT, PulseConfig.MAX_VOLUME_PERCENT),
            playDurationSeconds = playDur,
            nextTriggerAtMillis = prefs[Keys.NEXT_TRIGGER_AT],
            lastTriggeredAtMillis = prefs[Keys.LAST_TRIGGERED_AT],
            triggerCount = prefs[Keys.TRIGGER_COUNT] ?: 0
        )
    }

    suspend fun getConfig(): PulseConfig = configFlow.first()

    suspend fun setEnabled(enabled: Boolean, nextTriggerAtMillis: Long?) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.IS_ENABLED] = enabled
            if (nextTriggerAtMillis != null) {
                prefs[Keys.NEXT_TRIGGER_AT] = nextTriggerAtMillis
            } else {
                prefs.remove(Keys.NEXT_TRIGGER_AT)
            }
        }
    }

    suspend fun updateFrequencyBounds(minMinutes: Int, maxMinutes: Int) {
        val safeMin = minMinutes.coerceIn(PulseConfig.MIN_INTERVAL_BOUND, PulseConfig.MAX_INTERVAL_BOUND)
        val safeMax = maxMinutes.coerceIn(safeMin, PulseConfig.MAX_INTERVAL_BOUND)
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.MIN_INTERVAL_MIN] = safeMin
            prefs[Keys.MAX_INTERVAL_MIN] = safeMax
        }
    }

    suspend fun updateTimeWindow(startMinutesOfDay: Int, endMinutesOfDay: Int) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.WINDOW_START_MIN] = startMinutesOfDay.coerceIn(0, 1439)
            prefs[Keys.WINDOW_END_MIN] = endMinutesOfDay.coerceIn(0, 1439)
        }
    }

    suspend fun updateAudioSource(
        sourceType: AudioSourceType,
        customUri: String? = null,
        customName: String? = null
    ) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.AUDIO_SOURCE_TYPE] = sourceType.storageKey
            if (customUri != null) {
                prefs[Keys.CUSTOM_AUDIO_URI] = customUri
            }
            if (customName != null) {
                prefs[Keys.CUSTOM_AUDIO_NAME] = customName
            }
        }
    }

    suspend fun updateEnvelope(
        rampSeconds: Int,
        maxVolumePercent: Int,
        playDurationSeconds: Int
    ) {
        val safePlay = playDurationSeconds.coerceIn(
            PulseConfig.MIN_PLAY_DURATION_SECONDS,
            PulseConfig.MAX_PLAY_DURATION_SECONDS
        )
        val safeRamp = rampSeconds.coerceIn(
            PulseConfig.MIN_RAMP_SECONDS,
            PulseConfig.MAX_RAMP_SECONDS
        )
        val safeVol = maxVolumePercent.coerceIn(
            PulseConfig.MIN_VOLUME_PERCENT,
            PulseConfig.MAX_VOLUME_PERCENT
        )
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.RAMP_SECONDS] = safeRamp
            prefs[Keys.MAX_VOLUME_PERCENT] = safeVol
            prefs[Keys.PLAY_DURATION_SECONDS] = safePlay
        }
    }

    suspend fun updateNextTrigger(nextTriggerAtMillis: Long?) {
        context.pulseDataStore.edit { prefs ->
            if (nextTriggerAtMillis != null) {
                prefs[Keys.NEXT_TRIGGER_AT] = nextTriggerAtMillis
            } else {
                prefs.remove(Keys.NEXT_TRIGGER_AT)
            }
        }
    }

    suspend fun recordTrigger(timestampMillis: Long) {
        context.pulseDataStore.edit { prefs ->
            prefs[Keys.LAST_TRIGGERED_AT] = timestampMillis
            prefs[Keys.TRIGGER_COUNT] = (prefs[Keys.TRIGGER_COUNT] ?: 0) + 1
        }
    }
}
