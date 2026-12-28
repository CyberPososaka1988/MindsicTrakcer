package com.mindsictrakcer.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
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
import kotlinx.coroutines.runBlocking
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
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE listening_events (" +
                            "id TEXT NOT NULL PRIMARY KEY, " +
                            "deduplication_key TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO listening_events (id, deduplication_key) VALUES ('row-1', 'same')"
                    )
                    db.execSQL(
                        "INSERT INTO listening_events (id, deduplication_key) VALUES ('row-2', 'same')"
                    )
                    db.execSQL(
                        "INSERT INTO listening_events (id, deduplication_key) VALUES ('row-3', 'unique')"
                    )
                }

                override fun onUpgrade(
                    db: SupportSQLiteDatabase,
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

    @Test
    fun historicalRoomV1ModelFromInitialSourceCommitMigratesAndValidatesV2() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "historical-room-v1-" + UUID.randomUUID().toString() + ".db"

        val legacy = Room.databaseBuilder(
            context,
            HistoricalMindsicDatabaseV1::class.java,
            databaseName
        ).allowMainThreadQueries().build()

        try {
            legacy.listeningEventDao().insert(
                listOf(
                    HistoricalListeningEventV1Entity(
                        id = "historical-legacy-1",
                        trackId = "track-1",
                        trackTitle = "Historical track",
                        artist = "Historical artist",
                        album = null,
                        genre = null,
                        occurredAtEpochMs = null,
                        occurredDate = "2026-12-26",
                        trackDurationMs = null,
                        playedDurationMs = null,
                        source = "yandex",
                        receivedAtEpochMs = 1_000L,
                        deduplicationKey = "same-legacy-key",
                        eventTimePrecision = "DAY_ONLY"
                    ),
                    HistoricalListeningEventV1Entity(
                        id = "historical-legacy-2",
                        trackId = "track-1",
                        trackTitle = "Historical track",
                        artist = "Historical artist",
                        album = null,
                        genre = null,
                        occurredAtEpochMs = null,
                        occurredDate = "2026-12-26",
                        trackDurationMs = null,
                        playedDurationMs = null,
                        source = "yandex",
                        receivedAtEpochMs = 2_000L,
                        deduplicationKey = "same-legacy-key",
                        eventTimePrecision = "DAY_ONLY"
                    )
                )
            )

            var legacyIdentityHash: String? = null
            legacy.openHelper.readableDatabase.query(
                "SELECT identity_hash FROM room_master_table WHERE id = 42"
            ).use { cursor ->
                if (cursor.moveToFirst()) legacyIdentityHash = cursor.getString(0)
            }
            assertTrue("The historical v1 fixture was not created as a Room database.", !legacyIdentityHash.isNullOrBlank())
        } finally {
            legacy.close()
        }

        val migrated = Room.databaseBuilder(
            context,
            MindsicDatabase::class.java,
            databaseName
        ).addMigrations(MindsicDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val opened = migrated.openHelper.writableDatabase
            assertEquals("Historical Room v1 database did not migrate to v2.", 2, opened.version)

            val rows = mutableListOf<Pair<String, String>>()
            opened.query(
                "SELECT id, deduplication_key FROM listening_events ORDER BY rowid"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    rows += cursor.getString(0) to cursor.getString(1)
                }
            }
            assertEquals(2, rows.size)
            assertEquals(
                listOf("historical-legacy-1", "historical-legacy-2"),
                rows.map { it.first }
            )
            assertEquals(
                listOf("same-legacy-key", "same-legacy-key#migration-preserved:2"),
                rows.map { it.second }
            )

            var migratedIdentityHash: String? = null
            opened.query(
                "SELECT identity_hash FROM room_master_table WHERE id = 42"
            ).use { cursor ->
                if (cursor.moveToFirst()) migratedIdentityHash = cursor.getString(0)
            }
            assertTrue(
                "Room did not persist a v2 identity hash after the historical migration.",
                !migratedIdentityHash.isNullOrBlank()
            )

            var uniqueIndexFound = false
            opened.query("PRAGMA index_list('listening_events')").use { cursor ->
                while (cursor.moveToNext()) {
                    if (
                        cursor.getString(1) == "index_listening_events_deduplication_key" &&
                        cursor.getInt(2) == 1
                    ) {
                        uniqueIndexFound = true
                    }
                }
            }
            assertTrue("The v2 unique deduplication index is missing.", uniqueIndexFound)
        } finally {
            migrated.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun rowCount(database: SupportSQLiteDatabase): Int =
        database.query("SELECT COUNT(*) FROM listening_events").use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getInt(0)
        }

    @Test
    fun roomOpensVersionOneSchemaRunsMigrationAndValidatesVersionTwoIdentityHash() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "room-migration-" + UUID.randomUUID().toString() + ".db"
        val databaseFile = context.getDatabasePath(databaseName)

        val versionTwo = androidx.room.Room.databaseBuilder(
            context,
            MindsicDatabase::class.java,
            databaseName
        ).allowMainThreadQueries().build()

        try {
            assertEquals(2, versionTwo.openHelper.writableDatabase.version)
        } finally {
            versionTwo.close()
        }

        val legacy = android.database.sqlite.SQLiteDatabase.openDatabase(
            databaseFile.absolutePath,
            null,
            android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
        )
        try {
            // Version 1 had the same Room tables/columns but did not yet enforce
            // uniqueness for listening_events.deduplication_key.
            legacy.execSQL("DROP INDEX index_listening_events_deduplication_key")
            val insert = "INSERT INTO listening_events " +
                "(id, track_title, artist, source, received_at_epoch_ms, deduplication_key, event_time_precision) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)"
            legacy.execSQL(insert, arrayOf<Any?>("legacy-1", "Track", "Artist", "Yandex", 1000L, "same", "DAY_ONLY"))
            legacy.execSQL(insert, arrayOf<Any?>("legacy-2", "Track", "Artist", "Yandex", 2000L, "same", "DAY_ONLY"))
            legacy.version = 1
        } finally {
            legacy.close()
        }

        val migrated = androidx.room.Room.databaseBuilder(
            context,
            MindsicDatabase::class.java,
            databaseName
        ).addMigrations(MindsicDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val opened = migrated.openHelper.writableDatabase
            assertEquals(2, opened.version)

            val rows = mutableListOf<Pair<String, String>>()
            opened.query(
                "SELECT id, deduplication_key FROM listening_events ORDER BY rowid"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    rows += cursor.getString(0) to cursor.getString(1)
                }
            }
            assertEquals(
                listOf("legacy-1" to "same", "legacy-2" to "same#migration-preserved:2"),
                rows
            )

            var identityHash: String? = null
            opened.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use { cursor ->
                if (cursor.moveToFirst()) identityHash = cursor.getString(0)
            }
            assertTrue(!identityHash.isNullOrBlank())

            var uniqueIndexFound = false
            opened.query("PRAGMA index_list('listening_events')").use { cursor ->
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
        } finally {
            migrated.close()
            context.deleteDatabase(databaseName)
        }
    }

}
