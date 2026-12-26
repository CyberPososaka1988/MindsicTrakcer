package com.mindsictrakcer.app.data.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DatabaseBackupManagerTest {
    @Test
    fun boundedSnapshotReaderAcceptsDatabaseWithinLimit() {
        val file = File.createTempFile("mindsic-backup-test", ".db")
        try {
            val expected = byteArrayOf(1, 2, 3, 4)
            file.writeBytes(expected)

            assertArrayEquals(expected, DatabaseBackupManager.readSnapshotBounded(file, 4L))
        } finally {
            file.delete()
        }
    }

    @Test
    fun boundedSnapshotReaderRejectsOversizedDatabaseBeforeReading() {
        val file = File.createTempFile("mindsic-backup-test", ".db")
        try {
            file.writeBytes(byteArrayOf(1, 2, 3, 4))

            val error = runCatching {
                DatabaseBackupManager.readSnapshotBounded(file, 3L)
            }.exceptionOrNull()

            assertTrue(error is BackupException)
            assertTrue(error?.message.orEmpty().contains("допустимый предел"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun boundedSnapshotReaderRejectsEmptyDatabase() {
        val file = File.createTempFile("mindsic-backup-test", ".db")
        try {
            file.writeBytes(ByteArray(0))

            val error = runCatching {
                DatabaseBackupManager.readSnapshotBounded(file, 4L)
            }.exceptionOrNull()

            assertTrue(error is BackupException)
        } finally {
            file.delete()
        }
    }
}
