package com.example

import com.example.audio.VolumeCurve
import com.example.scheduler.TimeWindowCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class PulseLogicTest {

    @Test
    fun `daytime window checks boundaries accurately`() {
        val start = 10 * 60 // 10:00 AM
        val end = 22 * 60   // 10:00 PM

        assertFalse(TimeWindowCalculator.isWithinWindow(9 * 60 + 59, start, end))
        assertTrue(TimeWindowCalculator.isWithinWindow(10 * 60, start, end))
        assertTrue(TimeWindowCalculator.isWithinWindow(15 * 60 + 30, start, end))
        assertFalse(TimeWindowCalculator.isWithinWindow(22 * 60, start, end))
        assertFalse(TimeWindowCalculator.isWithinWindow(23 * 60, start, end))
    }

    @Test
    fun `overnight window handles midnight wrap-around`() {
        val start = 22 * 60 // 10:00 PM
        val end = 6 * 60    // 6:00 AM

        assertTrue(TimeWindowCalculator.isWithinWindow(22 * 60, start, end))
        assertTrue(TimeWindowCalculator.isWithinWindow(23 * 60 + 45, start, end))
        assertTrue(TimeWindowCalculator.isWithinWindow(2 * 60, start, end))
        assertFalse(TimeWindowCalculator.isWithinWindow(6 * 60, start, end))
        assertFalse(TimeWindowCalculator.isWithinWindow(14 * 60, start, end))
    }

    @Test
    fun `next trigger inside active window stays within random boundaries`() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 11, 27, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        val minTrigger = TimeWindowCalculator.computeNextTriggerTimeMillis(
            nowMillis = now,
            minIntervalMinutes = 30,
            maxIntervalMinutes = 60,
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 22 * 60,
            zoneId = zone,
            randomFraction = 0.0
        )
        assertEquals(now + 30 * 60_000L, minTrigger)

        val midTrigger = TimeWindowCalculator.computeNextTriggerTimeMillis(
            nowMillis = now,
            minIntervalMinutes = 30,
            maxIntervalMinutes = 60,
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 22 * 60,
            zoneId = zone,
            randomFraction = 0.5
        )
        assertEquals(now + 45 * 60_000L, midTrigger)
    }

    @Test
    fun `trigger near window end rolls over to next day window start`() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 11, 27, 21, 50, 0, 0, zone).toInstant().toEpochMilli()
        val expectedBase = ZonedDateTime.of(2026, 11, 28, 10, 0, 0, 0, zone).toInstant().toEpochMilli()

        val nextTrigger = TimeWindowCalculator.computeNextTriggerTimeMillis(
            nowMillis = now,
            minIntervalMinutes = 30,
            maxIntervalMinutes = 60,
            startMinuteOfDay = 10 * 60,
            endMinuteOfDay = 22 * 60,
            zoneId = zone,
            randomFraction = 0.0
        )
        assertEquals(expectedBase + 30 * 60_000L, nextTrigger)
    }

    @Test
    fun `volume curve starts silent, ramps progressively, plateaus, and stops`() {
        val startGain = VolumeCurve.computeGain(
            elapsedMillis = 0L,
            rampDurationSeconds = 10,
            maxVolumePercent = 80,
            totalDurationSeconds = 20
        )
        assertEquals(0f, startGain, 0.0001f)

        val midRampGain = VolumeCurve.computeGain(
            elapsedMillis = 5_000L,
            rampDurationSeconds = 10,
            maxVolumePercent = 80,
            totalDurationSeconds = 20
        )
        assertTrue(midRampGain > 0f && midRampGain < 0.8f)

        val plateauGain = VolumeCurve.computeGain(
            elapsedMillis = 12_000L,
            rampDurationSeconds = 10,
            maxVolumePercent = 80,
            totalDurationSeconds = 20
        )
        assertEquals(0.8f, plateauGain, 0.001f)

        val endGain = VolumeCurve.computeGain(
            elapsedMillis = 20_000L,
            rampDurationSeconds = 10,
            maxVolumePercent = 80,
            totalDurationSeconds = 20
        )
        assertEquals(0f, endGain, 0.0001f)
    }
}
