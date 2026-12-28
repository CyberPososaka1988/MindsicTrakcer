package com.mindsictrakcer.app.data.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class SyncIntervalTest {
    @Test
    fun parsesHoursMinutesSecondsAndMaximum() {
        val interval = SyncInterval.parse("336:00:00")
        assertEquals(336L, interval.hours)
        assertEquals(0, interval.minutes)
        assertEquals(0, interval.seconds)
        assertEquals(336L * 60L * 60L * 1000L, interval.workManagerIntervalMillis)
    }

    @Test
    fun clampsShortIntervalsToWorkManagerMinimumAndExposesNotice() {
        val interval = SyncInterval.parse("00:01:00")
        assertTrue(interval.requiresSystemDelayNotice)
        assertEquals(SyncInterval.MIN_WORK_INTERVAL_MILLIS, interval.workManagerIntervalMillis)
    }

    @Test
    fun rejectsMalformedAndOutOfRangeIntervals() {
        assertThrows(IllegalArgumentException::class.java) { SyncInterval.parse("1:2:3") }
        assertThrows(IllegalArgumentException::class.java) { SyncInterval.parse("337:00:00") }
        assertThrows(IllegalArgumentException::class.java) { SyncInterval.parse("00:60:00") }
        assertThrows(IllegalArgumentException::class.java) { SyncInterval.parse("00:00:00") }
    }
}
