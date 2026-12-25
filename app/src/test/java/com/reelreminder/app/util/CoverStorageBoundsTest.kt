package com.reelreminder.app.util

import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverStorageBoundsTest {

    @Test
    fun copyBoundedRejectsStreamsExceedingMaxSizeAndRemovesPartialFile() {
        val temp = File.createTempFile("cover_test_", ".jpg")
        try {
            val oversized = ByteArrayInputStream(ByteArray(2_000) { 1 })
            val ok = CoverStorage.copyBounded(oversized, temp, maxBytes = 1_024)
            assertFalse("Oversized cover stream must be rejected", ok)
            assertFalse("Partial oversized file must be deleted", temp.exists())

            val validBytes = ByteArray(512) { (it % 100).toByte() }
            val validStream: InputStream = ByteArrayInputStream(validBytes)
            val ok2 = CoverStorage.copyBounded(validStream, temp, maxBytes = 1_024)
            assertTrue(ok2)
            assertEquals(512L, temp.length())
        } finally {
            temp.delete()
        }
    }
}
