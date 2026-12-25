package com.reelreminder.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupValidationTest {

    @Test
    fun rejectsUnsafeOrNonHttpsUrlsAndTrimsValidOnes() {
        assertEquals("", BackupValidation.sanitizeImportedUrl("   "))
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            BackupValidation.sanitizeImportedUrl("https://youtu.be/dQw4w9WgXcQ?si=track")
        )
        assertNull(BackupValidation.sanitizeImportedUrl("http://example.com/insecure"))
        assertNull(BackupValidation.sanitizeImportedUrl("javascript:alert(1)"))
        assertNull(BackupValidation.sanitizeImportedUrl("https://127.0.0.1/admin"))
        assertNull(BackupValidation.sanitizeImportedUrl("https://instagram.com@evil.com/reel/1"))
    }

    @Test
    fun sanitizesCategoryNamesAndHexColors() {
        assertNull(BackupValidation.sanitizeCategoryName("   "))
        assertEquals("Study", BackupValidation.sanitizeCategoryName("  Study  "))
        assertEquals("#0a7f86", BackupValidation.sanitizeHexColor("#0a7f86", "#0f766e"))
        assertEquals("#0f766e", BackupValidation.sanitizeHexColor("not-a-color", "#0f766e"))
    }
}
