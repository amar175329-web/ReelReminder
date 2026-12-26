package com.reelreminder.app.util

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LinkMetadata(
    val title: String? = null,
    val author: String? = null,
    val description: String? = null,
    val thumbnailUrl: String? = null,
    val source: String? = null
)

/**
 * Pure JSON field extractor for official oEmbed payloads (works on both Android and JVM tests).
 * Never scrapes HTML pages; only reads fields explicitly returned by official oEmbed endpoints.
 */
object OEmbedParser {
    private val pTagRegex = Regex("""<p[^>]*>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlTagRegex = Regex("""<[^>]+>""")

    fun parseJson(rawJson: String, providerLabel: String): LinkMetadata? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null

        val title = extractJsonString(trimmed, "title")?.trim()?.ifEmpty { null }
        val author = extractJsonString(trimmed, "author_name")?.trim()?.ifEmpty { null }
        val thumb = sanitizeHttpsUrl(extractJsonString(trimmed, "thumbnail_url"))
        val html = extractJsonString(trimmed, "html")

        val quoteText = if (providerLabel == "X" && !html.isNullOrBlank()) {
            pTagRegex.find(html)?.groupValues?.get(1)
                ?.let { htmlTagRegex.replace(it, " ") }
                ?.let(::decodeHtmlEntities)
                ?.replace(Regex("""\s+"""), " ")
                ?.trim()
                ?.ifEmpty { null }
        } else {
            null
        }

        val description = when {
            !quoteText.isNullOrBlank() -> quoteText.take(220)
            !title.isNullOrBlank() && !author.isNullOrBlank() -> "$title — by $author".take(220)
            !title.isNullOrBlank() -> title.take(220)
            !author.isNullOrBlank() -> "Saved from $providerLabel · by $author"
            else -> null
        }

        if (title == null && author == null && description == null && thumb == null) {
            return null
        }

        return LinkMetadata(
            title = title ?: author,
            author = author,
            description = description,
            thumbnailUrl = thumb,
            source = providerLabel
        )
    }

    fun sanitizeHttpsUrl(raw: String?): String? {
        val candidate = raw?.trim().orEmpty()
        if (candidate.isEmpty()) return null
        return runCatching {
            val uri = URI(candidate)
            if (!uri.rawUserInfo.isNullOrEmpty()) return null
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
            if (uri.scheme?.lowercase() == "https" && LinkParser.isSafePublicHost(host)) {
                uri.toASCIIString()
            } else {
                null
            }
        }.getOrNull()
    }

    private fun extractJsonString(json: String, key: String): String? {
        val keyToken = "\"$key\""
        var start = 0
        while (true) {
            val idx = json.indexOf(keyToken, start)
            if (idx < 0) return null
            var pos = idx + keyToken.length
            while (pos < json.length && json[pos].isWhitespace()) pos++
            if (pos >= json.length || json[pos] != ':') {
                start = pos
                continue
            }
            pos++
            while (pos < json.length && json[pos].isWhitespace()) pos++
            if (pos >= json.length) return null
            if (json[pos] == 'n') return null
            if (json[pos] != '"') {
                start = pos + 1
                continue
            }
            pos++
            val sb = StringBuilder()
            while (pos < json.length) {
                val ch = json[pos]
                if (ch == '\\' && pos + 1 < json.length) {
                    val next = json[pos + 1]
                    when (next) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 5 < json.length) {
                                val hex = json.substring(pos + 2, pos + 6)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                pos += 4
                            }
                        }
                        else -> sb.append(next)
                    }
                    pos += 2
                } else if (ch == '"') {
                    return sb.toString()
                } else {
                    sb.append(ch)
                    pos++
                }
            }
            return null
        }
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&nbsp;", " ")
    }
}

/**
 * Fetches optional link preview metadata from official public oEmbed endpoints ONLY.
 * No HTML scraping, no unofficial endpoints, no Meta token bundled in app.
 * Instagram falls back gracefully until owner configures Meta oEmbed (see docs/META_OEMBED_SETUP.md).
 */
object OEmbedClient {
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 5_000
    private const val MAX_BYTES = 65_536

    fun providerLabelFor(rawUrl: String): String? {
        val host = runCatching { URI(rawUrl.trim()).host?.lowercase() }.getOrNull() ?: return null
        return when {
            host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com") -> "YouTube"
            host == "x.com" || host == "www.x.com" || host == "twitter.com" || host.endsWith(".twitter.com") -> "X"
            host == "pin.it" || host == "pinterest.com" || host.endsWith(".pinterest.com") -> "Pinterest"
            else -> null
        }
    }

    fun endpointFor(rawUrl: String): String? {
        val clean = OEmbedParser.sanitizeHttpsUrl(rawUrl) ?: return null
        val encoded = URLEncoder.encode(clean, "UTF-8")
        return when (providerLabelFor(clean)) {
            "YouTube" -> "https://www.youtube.com/oembed?url=$encoded&format=json"
            "X" -> "https://publish.twitter.com/oembed?url=$encoded&omit_script=true"
            "Pinterest" -> "https://www.pinterest.com/oembed.json?url=$encoded"
            else -> null
        }
    }

    internal fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var remaining = maxBytes.coerceAtLeast(0)
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
        return output.toByteArray()
    }

    suspend fun fetch(rawUrl: String): LinkMetadata? = withContext(Dispatchers.IO) {
        val provider = providerLabelFor(rawUrl) ?: return@withContext null
        val endpoint = endpointFor(rawUrl) ?: return@withContext null
        runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val bytes = conn.inputStream.use { input ->
                    readBoundedBytes(input, MAX_BYTES)
                }
                val body = String(bytes, Charsets.UTF_8)
                OEmbedParser.parseJson(body, provider)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
