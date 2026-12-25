package com.reelreminder.app.util

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OEmbedParserTest {

    @Test
    fun buildsOfficialOEmbedEndpointsAndUsesFallbackForInstagram() {
        val yt = OEmbedClient.endpointFor("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertNotNull(yt)
        assertTrue(yt!!.startsWith("https://www.youtube.com/oembed?url="))
        assertTrue(yt.endsWith("&format=json"))

        val ytShort = OEmbedClient.endpointFor("https://youtu.be/dQw4w9WgXcQ")
        assertNotNull(ytShort)
        assertTrue(ytShort!!.startsWith("https://www.youtube.com/oembed?url="))

        val xUrl = OEmbedClient.endpointFor("https://x.com/user/status/123456789")
        assertNotNull(xUrl)
        assertTrue(xUrl!!.startsWith("https://publish.twitter.com/oembed?url="))

        val pin = OEmbedClient.endpointFor("https://www.pinterest.com/pin/99360735523397542/")
        assertNotNull(pin)
        assertTrue(pin!!.startsWith("https://www.pinterest.com/oembed.json?url="))

        // Instagram uses fallback until owner configures Meta oEmbed
        assertNull(OEmbedClient.endpointFor("https://www.instagram.com/reel/AbCdE12345/"))
        assertNull(OEmbedClient.endpointFor("https://example.com/article"))
    }

    @Test
    fun parsesYouTubeOEmbedJsonSafely() {
        val json = """
            {
              "title": "Morning Mobility Routine",
              "author_name": "FitCoach",
              "thumbnail_url": "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
              "provider_name": "YouTube"
            }
        """.trimIndent()
        val meta = OEmbedParser.parseJson(json, "YouTube")
        assertNotNull(meta)
        assertEquals("Morning Mobility Routine", meta!!.title)
        assertEquals("FitCoach", meta.author)
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", meta.thumbnailUrl)
        assertTrue(meta.description!!.contains("Morning Mobility Routine"))
        assertTrue(meta.description!!.contains("FitCoach"))
    }

    @Test
    fun parsesXOEmbedBlockquoteAndDecodesEntities() {
        val json = """
            {
              "author_name": "Alice Dev",
              "provider_name": "Twitter",
              "html": "<blockquote class=\"twitter-tweet\"><p lang=\"en\">Build small &amp; real apps first &mdash; not giant prototypes.</p>&mdash; Alice (@alice)</blockquote>"
            }
        """.trimIndent()
        val meta = OEmbedParser.parseJson(json, "X")
        assertNotNull(meta)
        assertEquals("Alice Dev", meta!!.author)
        assertNull(meta.thumbnailUrl)
        assertEquals("Build small & real apps first — not giant prototypes.", meta.description)
    }

    @Test
    fun rejectsNonHttpsThumbnailsAndMalformedJson() {
        val httpThumb = """
            {"title":"Test","author_name":"Bob","thumbnail_url":"http://insecure.example/t.jpg"}
        """.trimIndent()
        val meta = OEmbedParser.parseJson(httpThumb, "Pinterest")
        assertNotNull(meta)
        assertNull(meta!!.thumbnailUrl)
        assertNull(OEmbedParser.parseJson("{broken", "YouTube"))
    }

    @Test
    fun parsesWithoutOrgJsonDependencyOnJvm() {
        // Test pure regex JSON parser handles escaped quotes and unicode cleanly
        val json = """{"title":"Hello \"World\" \u2014 Test","author_name":"Creator","thumbnail_url":"https:\/\/i.ytimg.com\/vi\/abc\/hqdefault.jpg"}"""
        val meta = OEmbedParser.parseJson(json, "YouTube")
        assertNotNull(meta)
        assertEquals("Hello \"World\" — Test", meta!!.title)
        assertEquals("https://i.ytimg.com/vi/abc/hqdefault.jpg", meta.thumbnailUrl)
    }

    @Test
    fun readBoundedBytesCapsPayloadWithoutApi33ReadNBytes() {
        val large = ByteArray(10_000) { (it % 127).toByte() }
        val result = OEmbedClient.readBoundedBytes(ByteArrayInputStream(large), 4_200)
        assertEquals(4_200, result.size)
        assertEquals(large[0], result[0])
        assertEquals(large[4_199], result[4_199])

        val small = ByteArray(12) { it.toByte() }
        val smallResult = OEmbedClient.readBoundedBytes(ByteArrayInputStream(small), 4_200)
        assertEquals(12, smallResult.size)
    }
}
