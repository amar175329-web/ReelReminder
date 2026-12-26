package com.reelreminder.app.util

import java.net.URI

enum class LinkPlatform(val label: String) {
    INSTAGRAM("Instagram"),
    YOUTUBE("YouTube"),
    X("X"),
    PINTEREST("Pinterest"),
    WEB("Link")
}

data class ParsedLink(
    val platform: LinkPlatform,
    val canonicalUrl: String,
    val itemId: String?,
    val host: String
)

/**
 * Issue 38: Strict HTTPS multi-platform link parser (Instagram, YouTube, X, Pinterest, other web).
 * Rejects non-HTTPS schemes, whitespace, localhost, and private/link-local IP literals.
 */
object LinkParser {
    private val urlRegex = Regex("""https://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private const val trailingPunctuation = ".,)]};:!?\"'…"

    private val trackingParams = setOf(
        "igsh", "igshid", "si", "feature", "pp", "s", "t", "ref_src", "ref_url",
        "fbclid", "gclid", "mc_cid", "mc_eid"
    )
    private val ytWatchRegex = Regex("""(?:^|[&?])v=([A-Za-z0-9_-]{6,})""")
    private val ytShortsRegex = Regex("""^/(?:shorts|embed|live)/([A-Za-z0-9_-]{6,})""")
    private val xStatusRegex = Regex("""^/([A-Za-z0-9_]+)/status/(\d+)""")
    private val pinIdRegex = Regex("""^/pin/(\d+)""")

    fun parse(rawUrl: String?): ParsedLink? {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isEmpty() || candidate.any { it.isWhitespace() }) return null

        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        if (!uri.rawUserInfo.isNullOrEmpty()) return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        if (scheme != "https" || !isSafePublicHost(host)) return null

        // Instagram: delegate strictly to ShortcodeParser for canonical reel links
        if (host == "instagram.com" || host == "www.instagram.com") {
            val ig = ShortcodeParser.parse(candidate) ?: return null
            return ParsedLink(
                platform = LinkPlatform.INSTAGRAM,
                canonicalUrl = ig.canonicalUrl,
                itemId = ig.shortcode,
                host = "www.instagram.com"
            )
        }

        // YouTube
        if (host == "youtu.be") {
            val id = uri.rawPath.orEmpty().trim('/').substringBefore('/').takeIf { it.length >= 6 }
            val canonical = if (id != null) "https://www.youtube.com/watch?v=$id" else stripTracking(uri)
            return ParsedLink(LinkPlatform.YOUTUBE, canonical, id, "www.youtube.com")
        }
        if (host == "youtube.com" || host.endsWith(".youtube.com")) {
            val path = uri.rawPath.orEmpty()
            val shortsMatch = ytShortsRegex.find(path)
            if (shortsMatch != null) {
                val id = shortsMatch.groupValues[1]
                return ParsedLink(LinkPlatform.YOUTUBE, "https://www.youtube.com/shorts/$id", id, "www.youtube.com")
            }
            val watchMatch = ytWatchRegex.find(uri.rawQuery.orEmpty())
            if (watchMatch != null) {
                val id = watchMatch.groupValues[1]
                return ParsedLink(LinkPlatform.YOUTUBE, "https://www.youtube.com/watch?v=$id", id, "www.youtube.com")
            }
            return ParsedLink(LinkPlatform.YOUTUBE, stripTracking(uri), null, host)
        }

        // X / Twitter
        if (host == "x.com" || host == "www.x.com" || host == "twitter.com" || host.endsWith(".twitter.com")) {
            val match = xStatusRegex.find(uri.rawPath.orEmpty())
            if (match != null) {
                val user = match.groupValues[1]
                val statusId = match.groupValues[2]
                return ParsedLink(LinkPlatform.X, "https://x.com/$user/status/$statusId", statusId, "x.com")
            }
            return ParsedLink(LinkPlatform.X, stripTracking(uri), null, host)
        }

        // Pinterest
        if (host == "pin.it") {
            return ParsedLink(LinkPlatform.PINTEREST, stripTracking(uri), uri.rawPath?.trim('/')?.ifBlank { null }, host)
        }
        if (host == "pinterest.com" || host.endsWith(".pinterest.com")) {
            val pinMatch = pinIdRegex.find(uri.rawPath.orEmpty())
            if (pinMatch != null) {
                val pinId = pinMatch.groupValues[1]
                return ParsedLink(LinkPlatform.PINTEREST, "https://www.pinterest.com/pin/$pinId/", pinId, "www.pinterest.com")
            }
            return ParsedLink(LinkPlatform.PINTEREST, stripTracking(uri), null, host)
        }

        // Other safe HTTPS web links
        return ParsedLink(LinkPlatform.WEB, stripTracking(uri), null, host)
    }

    fun extractFromText(text: String?): ParsedLink? {
        if (text.isNullOrBlank()) return null
        val match = urlRegex.find(text)?.value ?: return null
        val cleaned = match.trimEnd { it in trailingPunctuation }
        return parse(cleaned)
    }

    fun detectPlatform(rawUrl: String?): LinkPlatform =
        parse(rawUrl)?.platform ?: LinkPlatform.WEB

    internal fun isSafePublicHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return false
        if (!host.contains('.')) return false
        // Reject IPv6 loopback/bracketed literals
        if (host.startsWith("[") || host.contains(":")) return false
        // Reject shorthand numeric/hex/octal IPv4 forms (e.g. 127.1, 0x7f.1, 10.1)
        val labels = host.split('.')
        val allNumericOrHex = labels.all { label ->
            label.isNotEmpty() && (
                label.all { it.isDigit() } ||
                    (label.startsWith("0x", ignoreCase = true) && label.length > 2 && label.drop(2).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' })
                )
        }
        if (allNumericOrHex) {
            if (labels.size != 4 || labels.any { it.startsWith("0x", ignoreCase = true) || (it.length > 1 && it.startsWith("0")) }) {
                return false
            }
            val octets = labels.map { it.toIntOrNull() ?: return false }
            if (octets.any { it !in 0..255 }) return false
            val (a, b) = octets[0] to octets[1]
            if (a == 127 || a == 10 || a == 0 || a >= 224) return false
            if (a == 192 && b == 168) return false
            if (a == 172 && b in 16..31) return false
            if (a == 169 && b == 254) return false
            if (a == 100 && b in 64..127) return false
        }
        return true
    }

    private fun stripTracking(uri: URI): String {
        val rawQuery = uri.rawQuery.orEmpty()
        val keptParams = if (rawQuery.isBlank()) {
            ""
        } else {
            rawQuery.split("&")
                .filter { pair ->
                    val key = pair.substringBefore("=").lowercase()
                    key.isNotEmpty() && key !in trackingParams && !key.startsWith("utm_")
                }
                .joinToString("&")
        }
        val queryPart = if (keptParams.isNotEmpty()) "?$keptParams" else ""
        val pathPart = uri.rawPath.orEmpty()
        val portPart = if (uri.port > 0 && uri.port != 443) ":${uri.port}" else ""
        val lowerHost = uri.host?.lowercase()?.trimEnd('.').orEmpty()
        return "https://$lowerHost$portPart$pathPart$queryPart"
    }
}
