package com.reelreminder.app.util

import com.reelreminder.app.data.Category
import com.reelreminder.app.data.Reel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetscapeBookmarkExporterTest {

    @Test
    fun exportsStandardNetscapeFoldersEscapesHtmlAndDropsUnsafeLinks() {
        val categories = listOf(
            Category(id = 1L, name = "Morning & Fitness", gradientStart = "#0e7490", gradientEnd = "#155e75"),
            Category(id = 2L, name = "Empty", gradientStart = "#0f766e", gradientEnd = "#134e4a")
        )
        val reels = listOf(
            Reel(
                id = 10L,
                url = "https://youtu.be/dQw4w9WgXcQ?si=track",
                note = "Stretch <script>alert(1)</script>",
                metaDescription = "5 min \"daily\" flow",
                categoryId = 1L,
                createdAt = 1_760_000_000_000L
            ),
            Reel(
                id = 11L,
                url = "javascript:alert(1)",
                note = "Unsafe item",
                categoryId = 1L
            ),
            Reel(
                id = 12L,
                url = "https://x.com/alice/status/123456",
                note = "Orphan item",
                categoryId = 99L
            )
        )

        val html = NetscapeBookmarkExporter.export(categories, reels)

        assertTrue(html.startsWith("<!DOCTYPE NETSCAPE-Bookmark-file-1>"))
        assertTrue(html.contains("<H3>Morning &amp; Fitness</H3>"))
        assertTrue(html.contains("HREF=\"https://www.youtube.com/watch?v=dQw4w9WgXcQ\""))
        assertTrue(html.contains("ADD_DATE=\"1760000000\""))
        assertTrue(html.contains("Stretch &lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(html.contains("<DD>5 min &quot;daily&quot; flow"))
        assertFalse("Empty folder should be omitted", html.contains("<H3>Empty</H3>"))
        assertFalse("Unsafe javascript URL must be excluded", html.contains("javascript:"))
        assertTrue("Uncategorized valid links go to Unsorted", html.contains("<H3>Unsorted</H3>"))
    }
}
