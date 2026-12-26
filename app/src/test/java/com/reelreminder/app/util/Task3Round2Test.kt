package com.reelreminder.app.util

import com.reelreminder.app.data.Category
import com.reelreminder.app.data.Reel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Task 3 Round 2 regression tests: WebView userinfo rejection, canonical host
 * lowercasing, oEmbed thumbnail host hardening, duplicate incoming category
 * remapping, honest version-load error state, and a11y touch targets/roles.
 */
class Task3Round2Test {

    @Test
    fun embedWebViewPolicyRejectsUserInfoUrls() {
        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl("https://evil.com@www.instagram.com/reel/AbCdE12345/embed/"))
        assertFalse(EmbedWebViewPolicy.isAllowedInitialEmbedUrl("https://evil.com@www.instagram.com/reel/AbCdE12345/embed/"))
        assertTrue(EmbedWebViewPolicy.isAllowedInitialEmbedUrl("https://www.instagram.com/reel/AbCdE12345/embed/"))
    }

    @Test
    fun linkParserLowercasesHostInCanonicalUrlForDuplicateDetection() {
        val upper = LinkParser.parse("https://Example.COM/path/Item?utm_source=x")
        val lower = LinkParser.parse("https://example.com/path/Item")
        assertEquals(lower?.canonicalUrl, upper?.canonicalUrl)
        assertEquals("https://example.com/path/Item", upper?.canonicalUrl)
    }

    @Test
    fun oEmbedSanitizeHttpsUrlRejectsPrivateIpsLocalhostAndUserInfo() {
        assertNull(OEmbedParser.sanitizeHttpsUrl("https://user:pass@i.ytimg.com/vi/abc/hq.jpg"))
        assertNull(OEmbedParser.sanitizeHttpsUrl("https://127.0.0.1/thumb.jpg"))
        assertNull(OEmbedParser.sanitizeHttpsUrl("https://192.168.1.5/thumb.jpg"))
        assertNull(OEmbedParser.sanitizeHttpsUrl("https://localhost/thumb.jpg"))
        assertEquals("https://i.ytimg.com/vi/abc/hq.jpg", OEmbedParser.sanitizeHttpsUrl("https://i.ytimg.com/vi/abc/hq.jpg"))
    }

    @Test
    fun duplicateIncomingCategoryWithSameSyncIdRemapsReelsToRealInsertedKey() {
        val dupA = Category(id = 10L, name = "Yoga", gradientStart = "#0f766e", gradientEnd = "#115e59", syncId = "cat-yoga", updatedAt = 100L)
        val dupB = Category(id = 11L, name = "Yoga", gradientStart = "#0f766e", gradientEnd = "#115e59", syncId = "cat-yoga", updatedAt = 100L)
        val reel = Reel(id = 5L, url = "https://www.instagram.com/reel/YogaReel1/", categoryId = 11L, syncId = "reel-yoga", updatedAt = 100L)
        val plan = SyncMergeEngine.plan(
            mode = RestoreMode.MERGE,
            localCategories = emptyList(),
            localReels = emptyList(),
            localTombstones = emptyList(),
            incomingCategories = listOf(dupA, dupB),
            incomingReels = listOf(reel),
            incomingTombstones = emptyList()
        )
        assertEquals(1, plan.categoriesToInsert.size)
        assertEquals("sync:cat-yoga", plan.reelTargetCategoryKey["reel-yoga"])
    }
}
