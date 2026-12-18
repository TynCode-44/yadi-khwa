package com.yadikhwa.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUsageDetectorWindowTest {

    @Test
    fun `hasClockMovedBackwards detects backwards NTP wall-clock shifts beyond tolerance`() {
        assertFalse(
            AppUsageDetector.hasClockMovedBackwards(
                nowMs = 100_000L,
                lastProcessedEventTimeMs = 99_500L,
                sessionStartTimeMs = 80_000L
            )
        )
        // Tiny sub-second jitter within tolerance is ignored
        assertFalse(
            AppUsageDetector.hasClockMovedBackwards(
                nowMs = 100_000L,
                lastProcessedEventTimeMs = 101_000L,
                sessionStartTimeMs = 80_000L
            )
        )
        // Genuine backwards clock shift (> 1.5s) triggers self-heal
        assertTrue(
            AppUsageDetector.hasClockMovedBackwards(
                nowMs = 100_000L,
                lastProcessedEventTimeMs = 105_000L,
                sessionStartTimeMs = 80_000L
            )
        )
        assertTrue(
            AppUsageDetector.hasClockMovedBackwards(
                nowMs = 100_000L,
                lastProcessedEventTimeMs = 90_000L,
                sessionStartTimeMs = 120_000L
            )
        )
    }

    @Test
    fun `computeQueryWindowStart uses 5s window normally and expands up to 25s on delayed polls`() {
        val sessionStart = 1_000_000L

        // Normal 750ms poll interval -> standard 5,000ms sliding window
        val normalStart = AppUsageDetector.computeQueryWindowStart(
            nowMs = 1_020_000L,
            sessionStartTimeMs = sessionStart,
            lastPollWallTimeMs = 1_019_250L
        )
        assertEquals(1_015_000L, normalStart)

        // CPU-throttled poll delayed by 12 seconds -> expands back to lastPoll - 1s so no app launch is dropped
        val delayedStart = AppUsageDetector.computeQueryWindowStart(
            nowMs = 1_030_000L,
            sessionStartTimeMs = sessionStart,
            lastPollWallTimeMs = 1_018_000L
        )
        assertEquals(1_017_000L, delayedStart)

        // Very long gap (60 seconds) is capped at MAX_LOOKBACK_MS (25s)
        val cappedStart = AppUsageDetector.computeQueryWindowStart(
            nowMs = 1_100_000L,
            sessionStartTimeMs = sessionStart,
            lastPollWallTimeMs = 1_040_000L
        )
        assertEquals(1_100_000L - AppUsageDetector.MAX_LOOKBACK_MS, cappedStart)

        // Right after unlock, window never reaches earlier than sessionStart - 300ms
        val freshSessionStart = AppUsageDetector.computeQueryWindowStart(
            nowMs = 1_001_000L,
            sessionStartTimeMs = sessionStart,
            lastPollWallTimeMs = 1_000_250L
        )
        assertEquals(sessionStart - 300L, freshSessionStart)
    }
}
