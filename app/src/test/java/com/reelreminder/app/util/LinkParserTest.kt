package com.reelreminder.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LinkParserTest {

    @Test
    fun parsesInstagramAndStripsTracking() {
        val p = LinkParser.parse("https://www.instagram.com/reel/Di4nRt6AbCd/?igsh=abc")
        assertNotNull(p)
        assertEquals(LinkPlatform.INSTAGRAM, p!!.platform)
        assertEquals("https://www.instagram.com/reel/Di4nRt6AbCd/", p.canonicalUrl)
        assertEquals("Di4nRt6AbCd", p.itemId)
    }

    @Test
    fun parsesYouTubeWatchShortsAndShortLink() {
        val watch = LinkParser.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=tracking&t=12")
        assertEquals(LinkPlatform.YOUTUBE, watch?.platform)
        assertEquals("dQw4w9WgXcQ", watch?.itemId)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", watch?.canonicalUrl)

        val shorts = LinkParser.parse("https://youtube.com/shorts/AbC123_xYz9?feature=share")
        assertEquals(LinkPlatform.YOUTUBE, shorts?.platform)
        assertEquals("AbC123_xYz9", shorts?.itemId)
        assertEquals("https://www.youtube.com/shorts/AbC123_xYz9", shorts?.canonicalUrl)

        val youtuBe = LinkParser.parse("https://youtu.be/dQw4w9WgXcQ?si=xyz")
        assertEquals(LinkPlatform.YOUTUBE, youtuBe?.platform)
        assertEquals("dQw4w9WgXcQ", youtuBe?.itemId)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", youtuBe?.canonicalUrl)
    }

    @Test
    fun parsesXTwitterAndPinterest() {
        val x = LinkParser.parse("https://x.com/alice/status/123456789012345?s=20&t=xyz")
        assertEquals(LinkPlatform.X, x?.platform)
        assertEquals("123456789012345", x?.itemId)
        assertEquals("https://x.com/alice/status/123456789012345", x?.canonicalUrl)

        val tw = LinkParser.parse("https://twitter.com/bob/status/987654321?ref_src=twsrc")
        assertEquals(LinkPlatform.X, tw?.platform)
        assertEquals("987654321", tw?.itemId)

        val pin = LinkParser.parse("https://in.pinterest.com/pin/99360735523397542/?utm_source=copy")
        assertEquals(LinkPlatform.PINTEREST, pin?.platform)
        assertEquals("99360735523397542", pin?.itemId)
        assertEquals("https://www.pinterest.com/pin/99360735523397542/", pin?.canonicalUrl)

        val pinShort = LinkParser.parse("https://pin.it/AbCdEf123")
        assertEquals(LinkPlatform.PINTEREST, pinShort?.platform)
    }

    @Test
    fun parsesOtherHttpsLinksAndStripsCommonTrackingParams() {
        val web = LinkParser.parse("https://developer.android.com/guide?utm_source=foo&fbclid=bar&page=2")
        assertEquals(LinkPlatform.WEB, web?.platform)
        assertEquals("https://developer.android.com/guide?page=2", web?.canonicalUrl)
    }

    @Test
    fun extractsFirstHttpsLinkFromSharedText() {
        val extracted = LinkParser.extractFromText("Watch this! https://youtu.be/dQw4w9WgXcQ?si=123.")
        assertEquals(LinkPlatform.YOUTUBE, extracted?.platform)
        assertEquals("dQw4w9WgXcQ", extracted?.itemId)
    }

    @Test
    fun rejectsInsecureOrLocalOrMalformedUrls() {
        assertNull(LinkParser.parse("http://example.com/page"))
        assertNull(LinkParser.parse("javascript:alert(1)"))
        assertNull(LinkParser.parse("file:///etc/passwd"))
        assertNull(LinkParser.parse("content://media/external/images/1"))
        assertNull(LinkParser.parse("https://localhost:8080/test"))
        assertNull(LinkParser.parse("https://127.0.0.1/secret"))
        assertNull(LinkParser.parse("https://192.168.1.1/admin"))
        assertNull(LinkParser.parse("https://10.0.0.1/internal"))
        assertNull(LinkParser.parse("https://169.254.169.254/latest/meta-data/"))
        assertNull(LinkParser.parse("https://127.1/secret"))
        assertNull(LinkParser.parse("https://0x7f.0.0.1/secret"))
        assertNull(LinkParser.parse("https://100.64.0.1/internal"))
        assertNull(LinkParser.parse("https://instagram.com@evil.com/reel/AbCdE12345/"))
        assertNull(LinkParser.parse(""))
        assertNull(LinkParser.parse("not a url"))
    }
}
