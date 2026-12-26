package com.reelreminder.app.util

import android.annotation.SuppressLint
import android.webkit.WebSettings
import java.net.URI

/**
 * Security policy for the optional Instagram embed WebView (G5).
 * Ready to wire into PlayerScreen.kt once the UI branch merges (no composable edits here).
 */
object EmbedWebViewPolicy {
    private val ALLOWED_EXACT_HOSTS = setOf(
        "instagram.com",
        "www.instagram.com",
        "static.cdninstagram.com",
        "scontent.cdninstagram.com"
    )

    private val EMBED_PATH_REGEX = Regex("""^/reel/[A-Za-z0-9_-]{5,}/embed/?$""")

    /** Returns true only for HTTPS URLs without userinfo on allowlisted Instagram/Meta CDN hosts. */
    fun isAllowedNavigationUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return runCatching {
            val uri = URI(rawUrl.trim())
            if (!uri.rawUserInfo.isNullOrEmpty()) return false
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
            if (scheme != "https") return false
            host in ALLOWED_EXACT_HOSTS ||
                host.endsWith(".cdninstagram.com") ||
                host.endsWith(".fbcdn.net")
        }.getOrDefault(false)
    }

    /** Returns true only for canonical HTTPS Instagram reel embed URLs without userinfo. */
    fun isAllowedInitialEmbedUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return runCatching {
            val uri = URI(rawUrl.trim())
            if (!uri.rawUserInfo.isNullOrEmpty()) return false
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
            val path = uri.rawPath ?: return false
            scheme == "https" &&
                (host == "www.instagram.com" || host == "instagram.com") &&
                EMBED_PATH_REGEX.matches(path)
        }.getOrDefault(false)
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    fun applyHardenedSettings(settings: WebSettings) {
        // JavaScript is required exclusively for the Instagram public embed.
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.allowFileAccessFromFileURLs = false
        settings.allowUniversalAccessFromFileURLs = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.safeBrowsingEnabled = true
        settings.setSupportMultipleWindows(false)
        settings.javaScriptCanOpenWindowsAutomatically = false
    }
}
