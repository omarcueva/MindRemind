package com.example.audio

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
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ConfigRepository
import com.example.data.PulseConfig
import com.example.scheduler.TimeWindowCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class NotificationPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                ProgressiveAudioPlayer.stop()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIFICATION_ID)
                nm.cancel(SUMMARY_NOTIFICATION_ID)
                stopForegroundCompat(removeNotification = true)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PLAY, null -> {
                val isTest = intent?.getBooleanExtra(EXTRA_IS_TEST, false) ?: false
                ensureNotificationChannel(this)

                val initialNotification = buildPlayingNotification(
                    context = this,
                    isTest = isTest,
                    rampSeconds = intent?.getIntExtra(EXTRA_RAMP_SEC, 10) ?: 10,
                    maxVolumePercent = intent?.getIntExtra(EXTRA_MAX_VOL, 80) ?: 80,
                    playDurationSeconds = intent?.getIntExtra(EXTRA_DURATION_SEC, 20) ?: 20
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, initialNotification)
                }

                serviceScope.launch {
                    val repo = ConfigRepository(applicationContext)
                    val config = repo.getConfig()
                    if (!isTest) {
                        repo.recordTrigger(System.currentTimeMillis())
                    }
                    // Refresh notification text with persisted values
                    val updatedNotif = buildPlayingNotification(
                        context = this@NotificationPlaybackService,
                        isTest = isTest,
                        rampSeconds = config.effectiveRampSeconds,
                        maxVolumePercent = config.maxVolumePercent,
                        playDurationSeconds = config.playDurationSeconds
                    )
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, updatedNotif)

                    ProgressiveAudioPlayer.start(
                        context = applicationContext,
                        config = config,
                        isTestPreview = isTest,
                        onCompleted = {
                            if (isTest) {
                                stopForegroundCompat(removeNotification = true)
                            } else {
                                stopForegroundCompat(removeNotification = false)
                                postCompletedNotification(this@NotificationPlaybackService, config)
                            }
                            stopSelf()
                        }
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
    }

    override fun onDestroy() {
        ProgressiveAudioPlayer.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "pulsebell_silent_alerts"
        const val NOTIFICATION_ID = 4101
        const val SUMMARY_NOTIFICATION_ID = 4102

        const val ACTION_PLAY = "com.example.action.PLAY_PULSE"
        const val ACTION_STOP = "com.example.action.STOP_PULSE"

        private const val EXTRA_IS_TEST = "extra_is_test"
        private const val EXTRA_RAMP_SEC = "extra_ramp_sec"
        private const val EXTRA_MAX_VOL = "extra_max_vol"
        private const val EXTRA_DURATION_SEC = "extra_duration_sec"

        fun startPlayback(context: Context, config: PulseConfig, isTest: Boolean) {
            ensureNotificationChannel(context)
            val intent = Intent(context, NotificationPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_IS_TEST, isTest)
                putExtra(EXTRA_RAMP_SEC, config.effectiveRampSeconds)
                putExtra(EXTRA_MAX_VOL, config.maxVolumePercent)
                putExtra(EXTRA_DURATION_SEC, config.playDurationSeconds)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopPlayback(context: Context) {
            ProgressiveAudioPlayer.stop()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
            nm?.cancel(SUMMARY_NOTIFICATION_ID)
            try {
                context.stopService(Intent(context, NotificationPlaybackService::class.java))
            } catch (_: Exception) {
            }
        }

        fun buildStopBroadcastPendingIntent(context: Context, requestCode: Int = 2): PendingIntent {
            val intent = Intent(context, StopPlaybackReceiver::class.java).apply {
                action = ACTION_STOP
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val existing = nm.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.notification_channel_name),
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = context.getString(R.string.notification_channel_description)
                        // Silent channel so Android's system chime doesn't override the silent-to-max ramp
                        setSound(null, null)
                        enableVibration(false)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        fun buildPlayingNotification(
            context: Context,
            isTest: Boolean,
            rampSeconds: Int,
            maxVolumePercent: Int,
            playDurationSeconds: Int
        ): Notification {
            val openAppIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val stopBroadcastIntent = buildStopBroadcastPendingIntent(context, requestCode = 1)

            val title = if (isTest) {
                context.getString(R.string.notification_title_test)
            } else {
                context.getString(R.string.notification_title_live)
            }
            val body = "Ramping to $maxVolumePercent% over ${rampSeconds}s • Stops in ${playDurationSeconds}s"

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(false)
                .setSilent(true)
                .setContentIntent(openAppIntent)
                .setDeleteIntent(stopBroadcastIntent)
                .addAction(
                    android.R.drawable.ic_media_pause,
                    context.getString(R.string.notification_action_stop),
                    stopBroadcastIntent
                )
                .build()
        }

        fun postCompletedNotification(context: Context, config: PulseConfig) {
            ensureNotificationChannel(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIFICATION_ID)

            val openAppIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val stopBroadcastIntent = buildStopBroadcastPendingIntent(context, requestCode = 2)

            val timeLabel = TimeWindowCalculator.formatClockTimestamp(System.currentTimeMillis())
            val nextLabel = config.nextTriggerAtMillis?.let {
                " • Next around ${TimeWindowCalculator.formatClockTimestamp(it)}"
            } ?: ""

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(context.getString(R.string.notification_title_live))
                .setContentText("Triggered at $timeLabel$nextLabel")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setSilent(true)
                .setContentIntent(openAppIntent)
                .setDeleteIntent(stopBroadcastIntent)
                .build()

            try {
                nm.notify(SUMMARY_NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
            }
        }
    }
}
