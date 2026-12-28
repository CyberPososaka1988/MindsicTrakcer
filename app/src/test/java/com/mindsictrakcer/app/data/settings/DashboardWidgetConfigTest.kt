package com.mindsictrakcer.app.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DashboardWidgetConfigTest {
    @Test
    fun missingPreferenceUsesDefaultDashboard() {
        assertEquals(DashboardWidgetConfig.DEFAULTS, DashboardWidgetConfig.decode(null))
        assertEquals(DashboardWidgetConfig.DEFAULTS, DashboardWidgetConfig.decode(""))
    }

    @Test
    fun defaultDashboardIncludesSavedInsightPreview() {
        assertEquals(true, DashboardWidget.INSIGHTS in DashboardWidgetConfig.DEFAULTS)
    }

    @Test
    fun defaultDashboardIncludesDailyTimeline() {
        assertEquals(true, DashboardWidget.TIMELINE in DashboardWidgetConfig.DEFAULTS)
    }

    @Test
    fun previouslySavedDashboardSelectionDoesNotAutoEnableNewWidgets() {
        assertEquals(
            listOf(DashboardWidget.WELCOME, DashboardWidget.SUMMARY),
            DashboardWidgetConfig.decode("welcome,summary")
        )
    }

    @Test
    fun codecPreservesUserOrderAndEnabledWidgets() {
        val selected = listOf(
            DashboardWidget.SOURCES,
            DashboardWidget.WELCOME,
            DashboardWidget.LAST_IMPORT
        )
        assertEquals(selected, DashboardWidgetConfig.decode(DashboardWidgetConfig.encode(selected)))
    }

    @Test
    fun decoderIgnoresUnknownAndDuplicateIdsWithoutReorderingKnownWidgets() {
        assertEquals(
            listOf(DashboardWidget.SOURCES, DashboardWidget.WELCOME),
            DashboardWidgetConfig.decode("sources,unknown,welcome,sources")
        )
    }

    @Test
    fun toggleCanHideAndRestoreWidgetsButNeverHideTheLastOne() {
        val start = listOf(DashboardWidget.WELCOME, DashboardWidget.SUMMARY)
        assertEquals(
            listOf(DashboardWidget.SUMMARY),
            DashboardWidgetConfig.toggle(start, DashboardWidget.WELCOME, false)
        )
        assertEquals(
            listOf(DashboardWidget.SUMMARY, DashboardWidget.WELCOME),
            DashboardWidgetConfig.toggle(
                listOf(DashboardWidget.SUMMARY),
                DashboardWidget.WELCOME,
                true
            )
        )
        assertEquals(
            listOf(DashboardWidget.SUMMARY),
            DashboardWidgetConfig.toggle(
                listOf(DashboardWidget.SUMMARY),
                DashboardWidget.SUMMARY,
                false
            )
        )
    }

    @Test
    fun moveChangesOnlyRequestedNeighborOrderAndLeavesBoundsUnchanged() {
        val start = listOf(
            DashboardWidget.WELCOME,
            DashboardWidget.SUMMARY,
            DashboardWidget.SOURCES
        )
        assertEquals(
            listOf(DashboardWidget.SUMMARY, DashboardWidget.WELCOME, DashboardWidget.SOURCES),
            DashboardWidgetConfig.move(start, DashboardWidget.SUMMARY, -1)
        )
        assertEquals(start, DashboardWidgetConfig.move(start, DashboardWidget.WELCOME, -1))
        assertEquals(start, DashboardWidgetConfig.move(start, DashboardWidget.SOURCES, 1))
    }

    @Test
    fun encoderRejectsEmptyDashboard() {
        assertThrows(IllegalArgumentException::class.java) {
            DashboardWidgetConfig.encode(emptyList())
        }
    }
}
