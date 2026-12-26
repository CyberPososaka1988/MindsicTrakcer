package com.mindsictrakcer.app.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class MindsicDatabaseMigrationTest {
    @Test
    fun migrationPreservesRowsWithCollidingLegacyKeys() {
        val statements = mutableListOf<String>()
        val recordingDatabase = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, arguments ->
            assertEquals("execSQL", method.name)
            statements += arguments?.get(0) as String
            null
        } as SupportSQLiteDatabase

        MindsicDatabase.MIGRATION_1_2.migrate(recordingDatabase)

        assertEquals(2, statements.size)
        assertTrue(statements[0].trimStart().startsWith("UPDATE listening_events"))
        assertTrue(statements[0].contains("#migration-preserved:"))
        assertFalse(statements[0].contains("DELETE FROM listening_events"))
        assertTrue(statements[1].contains("CREATE UNIQUE INDEX"))
    }
}
