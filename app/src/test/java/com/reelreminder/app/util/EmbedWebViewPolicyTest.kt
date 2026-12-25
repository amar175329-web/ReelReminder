package com.reelreminder.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbedWebViewPolicyTest {

    @Test
    fun allowsHttpsInstagramAndCdnHostsOnly() {
        assertTrue(EmbedWebViewPolicy.isAllowedNavigationUrl("https://www.instagram.com/reel/AbCdE12345/embed/"))
        assertTrue(EmbedWebViewPolicy.isAllowedNavigationUrl("https://instagram.com/reel/AbCdE12345/"))
        assertTrue(EmbedWebViewPolicy.isAllowedNavigationUrl("https://static.cdninstagram.com/rsrc.php/foo.js"))
        assertTrue(EmbedWebViewPolicy.isAllowedNavigationUrl("https://scontent-bom1-1.cdninstagram.com/img.jpg"))
        assertTrue(EmbedWebViewPolicy.isAllowedNavigationUrl("https://video.fbcdn.net/v/clip.mp4"))

        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl("http://www.instagram.com/reel/AbCdE12345/embed/"))
        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl("javascript:alert(1)"))
        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl("file:///etc/passwd"))
        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl("content://com.android.contacts/data"))
        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl("https://instagram.com.evil.example/reel/AbCdE12345/"))
        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl("https://evil.example/fbcdn.net"))
        assertFalse(EmbedWebViewPolicy.isAllowedNavigationUrl(null))
    }

    @Test
    fun initialEmbedUrlRequiresCanonicalReelEmbedPath() {
        assertTrue(EmbedWebViewPolicy.isAllowedInitialEmbedUrl("https://www.instagram.com/reel/AbCdE12345/embed/"))
        assertTrue(EmbedWebViewPolicy.isAllowedInitialEmbedUrl("https://instagram.com/reel/Ab_Cd-123/embed"))
        assertFalse(EmbedWebViewPolicy.isAllowedInitialEmbedUrl("https://www.instagram.com/reel/AbCdE12345/"))
        assertFalse(EmbedWebViewPolicy.isAllowedInitialEmbedUrl("https://www.instagram.com/accounts/login/"))
        assertFalse(EmbedWebViewPolicy.isAllowedInitialEmbedUrl("https://static.cdninstagram.com/reel/AbCdE12345/embed/"))
    }
}
