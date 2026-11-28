package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.audio.NotificationPlaybackService
import com.example.audio.ProgressiveAudioPlayer
import com.example.data.ConfigRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PulseAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = ConfigRepository(appContext)
                val config = repo.getConfig()
                if (!config.isEnabled) {
                    return@launch
                }

                val now = System.currentTimeMillis()
                val inWindow = TimeWindowCalculator.isWithinWindow(
                    epochMillis = now,
                    startMinuteOfDay = config.windowStartMinutesOfDay,
                    endMinuteOfDay = config.windowEndMinutesOfDay
                )

                val scheduler = PulseScheduler(appContext)
                val nextTrigger = scheduler.scheduleNext(config, nowMillis = now)
                val updatedConfig = config.copy(nextTriggerAtMillis = nextTrigger)

                if (inWindow) {
                    try {
                        NotificationPlaybackService.startPlayback(
                            context = appContext,
                            config = updatedConfig,
                            isTest = false
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Foreground service start restricted; falling back to direct notification", e)
                        repo.recordTrigger(now)
                        NotificationPlaybackService.ensureNotificationChannel(appContext)
                        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                        val fallbackNotif = NotificationPlaybackService.buildPlayingNotification(
                            context = appContext,
                            isTest = false,
                            rampSeconds = updatedConfig.effectiveRampSeconds,
                            maxVolumePercent = updatedConfig.maxVolumePercent,
                            playDurationSeconds = updatedConfig.playDurationSeconds
                        )
                        try {
                            nm.notify(NotificationPlaybackService.NOTIFICATION_ID, fallbackNotif)
                        } catch (_: SecurityException) {
                        }
                        ProgressiveAudioPlayer.start(
                            context = appContext,
                            config = updatedConfig,
                            isTestPreview = false,
                            onCompleted = {
                                NotificationPlaybackService.postCompletedNotification(appContext, updatedConfig)
                            }
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "PulseAlarmReceiver"
    }
}
