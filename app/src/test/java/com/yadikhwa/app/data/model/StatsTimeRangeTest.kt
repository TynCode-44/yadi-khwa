package com.yadikhwa.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatsTimeRangeTest {

    @Test
    fun `last 7 days and last 30 days windows calculate inclusive rolling dates`() {
        val zone = ZoneId.of("Asia/Baghdad")
        val sampleToday = LocalDate.of(2026, 12, 5) // Saturday

        val todayStart = StatsTimeRange.TODAY.startTimestampMs(sampleToday, zone)
        val expectedToday = LocalDate.of(2026, 12, 5).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(expectedToday, todayStart)

        val sevenDaysStart = StatsTimeRange.THIS_WEEK.startTimestampMs(sampleToday, zone)
        val expected7Days = LocalDate.of(2026, 11, 29).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(expected7Days, sevenDaysStart)

        val thirtyDaysStart = StatsTimeRange.THIS_MONTH.startTimestampMs(sampleToday, zone)
        val expected30Days = LocalDate.of(2026, 11, 6).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(expected30Days, thirtyDaysStart)

        assertEquals(0L, StatsTimeRange.ALL_TIME.startTimestampMs(sampleToday, zone))
    }
}
