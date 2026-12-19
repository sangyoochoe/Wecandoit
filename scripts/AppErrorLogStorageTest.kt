package ai.storyteller.craftanything

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorLogStorageTest {
    @Test fun appendPersistsTimestampLevelMessageAndStackTrace() {
        val file = File.createTempFile("wecandoit-log", ".txt")
        try {
            AppErrorLogStorage.append(file, "2026-12-14 09:00:00", "ERROR", "fixture failure", IllegalStateException("fixture stack"))
            val text = AppErrorLogStorage.read(file)
            assertTrue(text.contains("2026-12-14 09:00:00 [ERROR]"))
            assertTrue(text.contains("fixture failure"))
            assertTrue(text.contains("IllegalStateException: fixture stack"))
        } finally { file.delete() }
    }

    @Test fun readReturnsHelpfulEmptyState() {
        val file = File.createTempFile("wecandoit-empty", ".txt")
        try {
            file.delete()
            assertEquals("아직 기록된 오류가 없습니다.", AppErrorLogStorage.read(file))
        } finally { file.delete() }
    }

    @Test fun trimKeepsOnlyLatestHundredRecords() {
        val file = File.createTempFile("wecandoit-retention", ".txt")
        try {
            repeat(125) { i -> AppErrorLogStorage.append(file, "time-$i", "ERROR", "message-$i") }
            val text = file.readText()
            assertFalse(text.contains("message-0"))
            assertTrue(text.contains("message-124"))
            assertEquals(100, Regex("(?m)^===== ").findAll(text).count())
        } finally { file.delete() }
    }

    @Test fun trimBoundsVeryLargeLog() {
        val file = File.createTempFile("wecandoit-size", ".txt")
        try {
            AppErrorLogStorage.append(file, "time", "ERROR", "x".repeat(600_000))
            assertTrue(file.length() <= AppErrorLogStorage.MAX_BYTES)
        } finally { file.delete() }
    }
}
