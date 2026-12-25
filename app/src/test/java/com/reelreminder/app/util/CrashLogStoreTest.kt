package com.reelreminder.app.util

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogStoreTest {

    @Test
    fun formatCrashReportIncludesMetadataAndRedactsUrlsAndNotes() {
        val ex = IllegalStateException(
            "Failed opening https://www.instagram.com/reel/SecretCode1/?igsh=xyz, note=My private note, url=instagram://media?id=999"
        )
        val report = CrashLogStore.formatCrashReport(
            throwable = ex,
            threadName = "main",
            appVersion = "6.1 (4)",
            androidVersion = "15 (SDK 35)",
            deviceModel = "Google Pixel 9",
            timestampIso = "2026-12-25T06:00:00Z"
        )

        assertTrue(report.contains("App: 6.1 (4)"))
        assertTrue(report.contains("Android: 15 (SDK 35)"))
        assertTrue(report.contains("Device: Google Pixel 9"))
        assertTrue(report.contains("Thread: main"))
        assertTrue(report.contains("IllegalStateException"))

        assertFalse(report.contains("https://"))
        assertFalse(report.contains("instagram.com"))
        assertFalse(report.contains("instagram://"))
        assertFalse(report.contains("SecretCode1"))
        assertFalse(report.contains("My private note"))
        assertTrue(report.contains("<redacted-url>"))
        assertTrue(report.contains("note=<redacted>"))
        assertTrue(report.contains("url=<redacted>"))
    }

    @Test
    fun saveLoadClearOverwriteLastCrashOnly() {
        val dir = Files.createTempDirectory("rr-crash-test").toFile()
        try {
            val file = dir.resolve("last_crash.log")
            assertNull(CrashLogStore.loadFromFile(file))

            CrashLogStore.saveToFile(file, "first crash")
            assertEquals("first crash", CrashLogStore.loadFromFile(file))

            CrashLogStore.saveToFile(file, "second crash")
            assertEquals("second crash", CrashLogStore.loadFromFile(file))

            CrashLogStore.clearFile(file)
            assertNull(CrashLogStore.loadFromFile(file))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun truncatesOversizedStackTraces() {
        val huge = RuntimeException("X".repeat(25_000))
        val report = CrashLogStore.formatCrashReport(
            throwable = huge,
            threadName = "worker",
            appVersion = "6.1 (4)",
            androidVersion = "15 (SDK 35)",
            deviceModel = "TestDevice",
            timestampIso = "2026-12-25T06:00:00Z"
        )
        assertTrue(report.length <= 16_384)
        assertTrue(report.endsWith("... [truncated]"))
    }
}
