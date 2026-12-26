package com.reelreminder.app.util

import com.reelreminder.app.cloud.RestDriveAppDataClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Task 3 Round 3 regression tests: ShortcodeParser path-only & userinfo rejection,
 * UrlExtractor userinfo rejection, and RestDriveAppDataClient timestamp fallback.
 */
class Task3Round3Test {

    @Test
    fun shortcodeParserRejectsQueryStringSpoofingAndUserInfo() {
        assertNull(ShortcodeParser.parse("https://www.instagram.com/?next=https://instagram.com/reel/FAKE123/"))
        assertNull(ShortcodeParser.parse("https://evil.com@www.instagram.com/reel/AbCdE12345/"))
        assertNull(ShortcodeParser.parse("https://www.instagram.com/reel/AbCdE12345evilpath/extra"))
        assertEquals(
            "https://www.instagram.com/reel/AbCdE12345/",
            ShortcodeParser.parse("https://www.instagram.com/reel/AbCdE12345/?igsh=abc")?.canonicalUrl
        )
    }

    @Test
    fun urlExtractorRejectsUserInfoUrls() {
        assertFalse(UrlExtractor.isValidInstagramUrl("https://evil.com@www.instagram.com/reel/AbCdE12345/"))
        assertTrue(UrlExtractor.isValidInstagramUrl("https://www.instagram.com/reel/AbCdE12345/"))
    }

    @Test
    fun driveClientFallsBackToFilenameTimestampWhenCreatedTimeMissing() {
        val client = RestDriveAppDataClient(accessTokenProvider = { "unused" })
        val json = JSONObject().apply {
            put("id", "file123")
            put("name", "${RestDriveAppDataClient.BACKUP_PREFIX}1766700000000.zip")
            put("size", "4096")
        }
        val parsed = client.parseSingleFile(json)
        assertEquals(1766700000000L, parsed.createdTimeMillis)
        assertEquals(4096L, parsed.sizeBytes)
    }
}
