package com.mindsictrakcer.app.data.db

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Diagnostic scale smoke tests for the unbounded mood-history observation currently collected by
 * the app shell. Timings are recorded for comparison, not asserted: emulator speed varies and
 * these tests must not turn infrastructure noise into a flaky performance gate.
 */
@RunWith(AndroidJUnit4::class)
class MoodEntryDaoScaleInstrumentedTest {

    @Test
    fun inMemoryHistoryAndSingleDayQueriesReturnExpectedRowsAtTenThousandEntries() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val database = Room.inMemoryDatabaseBuilder(context, MindsicDatabase::class.java)
                .allowMainThreadQueries()
                .build()

            try {
                runScaleScenario(database, "in_memory")
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun fileBackedHistoryAndSingleDayQueriesReturnExpectedRowsAtTenThousandEntries() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val databaseName = "mood-scale-${SystemClock.elapsedRealtimeNanos()}.db"
            val database = Room.databaseBuilder(context, MindsicDatabase::class.java, databaseName)
                .allowMainThreadQueries()
                .build()

            try {
                runScaleScenario(database, "file_backed")
            } finally {
                database.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    private suspend fun runScaleScenario(database: MindsicDatabase, storage: String) {
        val rowCount = 10_000
        val entries = (0 until rowCount).map { index ->
            val day = LocalDate.of(2025, 1, 1).plusDays((index % 365).toLong())
            MoodEntryEntity(
                id = "scale-mood-$index",
                sourceKey = "scale-source-$index",
                occurredAtLocal = "$day 12:00",
                timeZoneId = "UTC",
                mood = (index % 10).toDouble(),
                energy = (index % 7).toDouble(),
                stress = (index % 5).toDouble(),
                sourceRowNumber = index,
                sourceBatchId = "scale-batch",
                importedAtEpochMs = index.toLong()
            )
        }

        val insertStarted = SystemClock.elapsedRealtimeNanos()
        val inserted = database.moodEntryDao().insertIgnore(entries)
        val insertMillis = (SystemClock.elapsedRealtimeNanos() - insertStarted) / 1_000_000

        val fullQueryStarted = SystemClock.elapsedRealtimeNanos()
        val allRows = database.moodEntryDao().observeAll().first()
        val fullQueryMillis = (SystemClock.elapsedRealtimeNanos() - fullQueryStarted) / 1_000_000

        val dayQueryStarted = SystemClock.elapsedRealtimeNanos()
        val oneDayRows = database.moodEntryDao().getForPeriod("2025-01-01", "2025-01-01")
        val dayQueryMillis = (SystemClock.elapsedRealtimeNanos() - dayQueryStarted) / 1_000_000
        val expectedDayRows = (0 until rowCount).count { it % 365 == 0 }

        assertEquals("The fixture should insert every unique row.", rowCount, inserted.size)
        assertTrue("No fixture row should be ignored as a conflict.", inserted.all { it != -1L })
        assertEquals("The unbounded history query must retain every row.", rowCount, allRows.size)
        assertEquals(
            "The bounded query must return only the requested calendar day.",
            expectedDayRows,
            oneDayRows.size
        )
        assertTrue(
            "The full history query must preserve descending date and source-row order.",
            allRows.zipWithNext().all { (newer, older) ->
                newer.occurredAtLocal > older.occurredAtLocal ||
                    (newer.occurredAtLocal == older.occurredAtLocal &&
                        newer.sourceRowNumber >= older.sourceRowNumber)
            }
        )

        Log.i(
            TAG,
            "storage=$storage rows=$rowCount insert_ms=$insertMillis " +
                "full_history_query_ms=$fullQueryMillis single_day_rows=${oneDayRows.size} " +
                "single_day_query_ms=$dayQueryMillis"
        )
    }

    private companion object {
        const val TAG = "MoodEntryDaoScale"
    }
}
