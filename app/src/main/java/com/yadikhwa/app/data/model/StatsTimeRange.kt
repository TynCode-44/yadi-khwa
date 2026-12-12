package com.yadikhwa.app.data.model

import java.time.LocalDate
import java.time.ZoneId

enum class StatsTimeRange {
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    ALL_TIME;

    fun startTimestampMs(
        today: LocalDate = LocalDate.now(ZoneId.systemDefault()),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        return when (this) {
            TODAY -> today.atStartOfDay(zoneId).toInstant().toEpochMilli()
            THIS_WEEK -> today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
            THIS_MONTH -> today.minusDays(29).atStartOfDay(zoneId).toInstant().toEpochMilli()
            ALL_TIME -> 0L
        }
    }
}
