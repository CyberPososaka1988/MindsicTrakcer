package com.mindsictrakcer.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MindsicDatabaseMigrationInstrumentedTest {
    @Test
    fun migrationExecutesAgainstSqliteAndPreservesEveryLegacyRowBeforeUniqueIndex() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "migration-" + UUID.randomUUID().toString() + ".db"
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(database: SupportSQLiteDatabase) {
                    database.execSQL(
                        "CREATE TABLE listening_events (" +
                            "id TEXT NOT NULL PRIMARY KEY, " +
                            "deduplication_key TEXT NOT NULL)"
                    )
                    database.execSQL(
                        "INSERT INTO listening_events (id, deduplication_key) VALUES ('row-1', 'same')"
                    )
                    database.execSQL(
                        "INSERT INTO listening_events (id, deduplication_key) VALUES ('row-2', 'same')"
                    )
                    database.execSQL(
                        "INSERT INTO listening_events (id, deduplication_key) VALUES ('row-3', 'unique')"
                    )
                }

                override fun onUpgrade(
                    database: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val database = helper.writableDatabase
            assertEquals(3, rowCount(database))

            MindsicDatabase.MIGRATION_1_2.migrate(database)

            val rows = mutableListOf<Pair<String, String>>()
            database.query(
                "SELECT id, deduplication_key FROM listening_events ORDER BY rowid"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    rows.add(Pair(cursor.getString(0), cursor.getString(1)))
                }
            }

            assertEquals(3, rows.size)
            assertEquals(
                listOf("row-1", "row-2", "row-3"),
                rows.map { it.first }
            )
            assertEquals(
                listOf("same", "same#migration-preserved:2", "unique"),
                rows.map { it.second }
            )

            var uniqueIndexFound = false
            database.query("PRAGMA index_list('listening_events')").use { cursor ->
                while (cursor.moveToNext()) {
                    if (
                        cursor.getString(1) == "index_listening_events_deduplication_key" &&
                        cursor.getInt(2) == 1
                    ) {
                        uniqueIndexFound = true
                    }
                }
            }
            assertTrue(uniqueIndexFound)

            val conflict = runCatching {
                database.execSQL(
                    "INSERT INTO listening_events (id, deduplication_key) VALUES ('collision', 'same')"
                )
            }.exceptionOrNull()
            assertNotNull(conflict)
            assertTrue(conflict is SQLiteConstraintException)

            database.execSQL(
                "INSERT INTO listening_events (id, deduplication_key) VALUES ('row-4', 'fresh')"
            )
            assertEquals(4, rowCount(database))
        } finally {
            helper.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun rowCount(database: SupportSQLiteDatabase): Int =
        database.query("SELECT COUNT(*) FROM listening_events").use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getInt(0)
        }
}
