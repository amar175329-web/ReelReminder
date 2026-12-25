package com.reelreminder.app.util

import com.reelreminder.app.data.Reel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DuplicateDetectorTest {

    private val existing = listOf(
        Reel(id = 1L, url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ", categoryId = 1L),
        Reel(id = 2L, url = "https://www.instagram.com/reel/AbCdE12345/", categoryId = 2L)
    )

    @Test
    fun detectsCanonicalDuplicatesAcrossTrackingParamsAndShortLinks() {
        val ytDup = DuplicateDetector.findDuplicate("https://youtu.be/dQw4w9WgXcQ?si=share123", existing)
        assertNotNull(ytDup)
        assertEquals(1L, ytDup!!.id)

        val igDup = DuplicateDetector.findDuplicate("https://instagram.com/reel/AbCdE12345/?igsh=xyz", existing)
        assertNotNull(igDup)
        assertEquals(2L, igDup!!.id)

        // Editing the same reel must not warn against itself
        assertNull(
            DuplicateDetector.findDuplicate(
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                existing,
                excludeReelId = 1L
            )
        )
        assertNull(DuplicateDetector.findDuplicate("https://www.youtube.com/watch?v=uniqueVideo", existing))
    }

    @Test
    fun filterNonDuplicatesSkipsExistingAndInBatchRepeats() {
        val incoming = listOf(
            Reel(url = "https://youtu.be/dQw4w9WgXcQ?t=5"),
            Reel(url = "https://x.com/alice/status/999888777?s=20"),
            Reel(url = "https://twitter.com/alice/status/999888777?ref_src=tw")
        )
        val result = DuplicateDetector.filterNonDuplicates(incoming, existing)
        assertEquals(1, result.uniqueReels.size)
        assertEquals(2, result.skippedCount)
        assertEquals("https://x.com/alice/status/999888777?s=20", result.uniqueReels.first().url)
    }
}
