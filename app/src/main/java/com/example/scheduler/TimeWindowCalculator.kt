package com.example.scheduler

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.random.Random

object TimeWindowCalculator {

    private const val MINUTES_PER_DAY = 1440

    fun isWithinWindow(
        minuteOfDay: Int,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int
    ): Boolean {
        val m = minuteOfDay.floorMod(MINUTES_PER_DAY)
        val start = startMinuteOfDay.floorMod(MINUTES_PER_DAY)
        val end = endMinuteOfDay.floorMod(MINUTES_PER_DAY)
        return when {
            start == end -> true // 24-hour active window
            start < end -> m in start until end
            else -> m >= start || m < end // Overnight window (e.g., 22:00 to 06:00)
        }
    }

    fun isWithinWindow(
        epochMillis: Long,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val minuteOfDay = zdt.hour * 60 + zdt.minute
        return isWithinWindow(minuteOfDay, startMinuteOfDay, endMinuteOfDay)
    }

    fun activeDurationMinutes(startMinuteOfDay: Int, endMinuteOfDay: Int): Int {
        val start = startMinuteOfDay.floorMod(MINUTES_PER_DAY)
        val end = endMinuteOfDay.floorMod(MINUTES_PER_DAY)
        return if (start == end) {
            MINUTES_PER_DAY
        } else if (start < end) {
            end - start
        } else {
            (MINUTES_PER_DAY - start) + end
        }
    }

    fun computeNextTriggerTimeMillis(
        nowMillis: Long,
        minIntervalMinutes: Int,
        maxIntervalMinutes: Int,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
        randomFraction: Double = Random.nextDouble()
    ): Long {
        val safeMin = minIntervalMinutes.coerceAtLeast(1)
        val safeMax = maxIntervalMinutes.coerceAtLeast(safeMin)
        val clampedFraction = randomFraction.coerceIn(0.0, 0.999999)

        val minMs = safeMin * 60_000L
        val spanMs = (safeMax - safeMin) * 60_000L
        val delayMs = minMs + (spanMs * clampedFraction).toLong()

        val start = startMinuteOfDay.floorMod(MINUTES_PER_DAY)
        val end = endMinuteOfDay.floorMod(MINUTES_PER_DAY)

        // 24-hour window: always valid
        if (start == end) {
            return nowMillis + delayMs
        }

        val currentlyInWindow = isWithinWindow(nowMillis, start, end, zoneId)
        if (currentlyInWindow) {
            val candidate = nowMillis + delayMs
            val currentWindowEnd = findCurrentWindowEndMillis(nowMillis, start, end, zoneId)
            if (candidate < currentWindowEnd) {
                return candidate
            }
        }

        // Outside active window OR candidate pushed past today's window end -> next window start + delay
        val nextStart = findNextWindowStartMillis(nowMillis, start, zoneId)
        val nextWindowLengthMs = activeDurationMinutes(start, end) * 60_000L
        return if (delayMs < nextWindowLengthMs) {
            nextStart + delayMs
        } else {
            // If configured delay exceeds total window duration, fire inside the window proportionally
            nextStart + (nextWindowLengthMs * clampedFraction).toLong().coerceAtLeast(1_000L)
        }
    }

    fun findNextWindowStartMillis(
        afterMillis: Long,
        startMinuteOfDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val start = startMinuteOfDay.floorMod(MINUTES_PER_DAY)
        val startTime = LocalTime.of(start / 60, start % 60)
        val zdt = Instant.ofEpochMilli(afterMillis).atZone(zoneId)
        var candidate = zdt.toLocalDate().atTime(startTime).atZone(zoneId)
        if (!candidate.toInstant().toEpochMilli().let { it > afterMillis }) {
            candidate = candidate.plusDays(1)
        }
        return candidate.toInstant().toEpochMilli()
    }

    private fun findCurrentWindowEndMillis(
        nowMillis: Long,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int,
        zoneId: ZoneId
    ): Long {
        val end = endMinuteOfDay.floorMod(MINUTES_PER_DAY)
        val endTime = LocalTime.of(end / 60, end % 60)
        val zdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val nowMinute = zdt.hour * 60 + zdt.minute
        var candidate = zdt.toLocalDate().atTime(endTime).atZone(zoneId)
        if (startMinuteOfDay > endMinuteOfDay && nowMinute >= startMinuteOfDay) {
            // Overnight window currently before midnight: end is tomorrow
            candidate = candidate.plusDays(1)
        } else if (candidate.toInstant().toEpochMilli() <= nowMillis) {
            candidate = candidate.plusDays(1)
        }
        return candidate.toInstant().toEpochMilli()
    }

    fun formatTimeOfDay(minuteOfDay: Int, is24Hour: Boolean = false): String {
        val m = minuteOfDay.floorMod(MINUTES_PER_DAY)
        val hour = m / 60
        val minute = m % 60
        return if (is24Hour) {
            String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
        } else {
            val amPm = if (hour < 12) "AM" else "PM"
            val hour12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, amPm)
        }
    }

    fun formatRemainingDuration(remainingMillis: Long): String {
        if (remainingMillis <= 0L) return "0s"
        val totalSeconds = remainingMillis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0 -> String.format(Locale.getDefault(), "%dh %02dm", hours, minutes)
            minutes > 0 -> String.format(Locale.getDefault(), "%dm %02ds", minutes, seconds)
            else -> String.format(Locale.getDefault(), "%ds", seconds)
        }
    }

    fun formatClockTimestamp(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zdt: ZonedDateTime = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val minuteOfDay = zdt.hour * 60 + zdt.minute
        return formatTimeOfDay(minuteOfDay, is24Hour = false)
    }

    private fun Int.floorMod(modulus: Int): Int {
        val r = this % modulus
        return if (r < 0) r + modulus else r
    }
}
