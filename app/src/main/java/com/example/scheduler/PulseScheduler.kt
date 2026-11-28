package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.ConfigRepository
import com.example.data.PulseConfig

class PulseScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val repository = ConfigRepository(context)

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    suspend fun scheduleNext(config: PulseConfig, nowMillis: Long = System.currentTimeMillis()): Long {
        val nextTriggerMillis = TimeWindowCalculator.computeNextTriggerTimeMillis(
            nowMillis = nowMillis,
            minIntervalMinutes = config.minIntervalMinutes,
            maxIntervalMinutes = config.maxIntervalMinutes,
            startMinuteOfDay = config.windowStartMinutesOfDay,
            endMinuteOfDay = config.windowEndMinutesOfDay
        )

        val pendingIntent = buildPendingIntent(context)
        alarmManager.cancel(pendingIntent)

        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextTriggerMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextTriggerMillis,
                pendingIntent
            )
        }

        repository.setEnabled(enabled = true, nextTriggerAtMillis = nextTriggerMillis)
        return nextTriggerMillis
    }

    suspend fun rescheduleIfEnabled(nowMillis: Long = System.currentTimeMillis()): Long? {
        val config = repository.getConfig()
        return if (config.isEnabled) {
            scheduleNext(config, nowMillis)
        } else {
            cancel()
            null
        }
    }

    suspend fun cancel() {
        alarmManager.cancel(buildPendingIntent(context))
        repository.setEnabled(enabled = false, nextTriggerAtMillis = null)
    }

    companion object {
        private const val REQUEST_CODE = 4201

        fun buildPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, PulseAlarmReceiver::class.java)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
