package com.mindsictrakcer.app.data.yandex

import androidx.work.WorkInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YandexSyncSchedulePolicyTest {
    @Test
    fun exposesEarliestEligibilityOnlyForEnqueuedWork() {
        assertEquals(
            1_800_000L,
            YandexSyncSchedulePolicy.nextEligibleAt(WorkInfo.State.ENQUEUED, 1_800_000L)
        )
        assertNull(YandexSyncSchedulePolicy.nextEligibleAt(WorkInfo.State.RUNNING, 1_800_000L))
        assertNull(YandexSyncSchedulePolicy.nextEligibleAt(WorkInfo.State.SUCCEEDED, 1_800_000L))
    }

    @Test
    fun treatsUnknownAndNonEnqueuedTimesAsUnavailable() {
        assertNull(YandexSyncSchedulePolicy.nextEligibleAt(WorkInfo.State.ENQUEUED, Long.MAX_VALUE))
        assertNull(YandexSyncSchedulePolicy.nextEligibleAt(WorkInfo.State.CANCELLED, Long.MAX_VALUE))
    }
}
