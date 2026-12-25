package com.reelreminder.app.util

import com.reelreminder.app.data.Category
import com.reelreminder.app.data.Reel

/**
 * Phase C (#3): Exports saved items as a standard Netscape HTML bookmarks file
 * (imports into Chrome, Firefox, Edge, Raindrop.io, Karakeep, etc. with folders = collections).
 * Escapes all text and only exports validated HTTPS links (zero XSS / javascript: risk).
 */
object NetscapeBookmarkExporter {

    fun export(categories: List<Category>, reels: List<Reel>): String {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<!-- Exported by ReelReminder (local-only, no account required) -->")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<TITLE>ReelReminder Bookmarks</TITLE>")
        sb.appendLine("<H1>ReelReminder Bookmarks</H1>")
        sb.appendLine("<DL><p>")

        val knownCategoryIds = categories.map { it.id }.toSet()
        categories.forEach { category ->
            val items = reels.filter { it.categoryId == category.id }
            appendFolder(sb, category.name, items)
        }
        val uncategorized = reels.filter { it.categoryId !in knownCategoryIds }
        if (uncategorized.isNotEmpty()) {
            appendFolder(sb, "Unsorted", uncategorized)
        }

        sb.appendLine("</DL><p>")
        return sb.toString()
    }

    private fun appendFolder(sb: StringBuilder, folderName: String, items: List<Reel>) {
        val safeItems = items.mapNotNull { reel ->
            val safeUrl = LinkParser.parse(reel.url)?.canonicalUrl ?: return@mapNotNull null
            reel to safeUrl
        }
        if (safeItems.isEmpty()) return

        sb.appendLine("    <DT><H3>${escapeHtml(folderName)}</H3>")
        sb.appendLine("    <DL><p>")
        safeItems.forEach { (reel, safeUrl) ->
            val addDateSec = (reel.createdAt / 1000L).coerceAtLeast(0L)
            val title = reel.note.trim()
                .ifEmpty { reel.metaTitle?.trim().orEmpty() }
                .ifEmpty { "${LinkParser.detectPlatform(safeUrl).label} link" }
            sb.appendLine("        <DT><A HREF=\"${escapeHtml(safeUrl)}\" ADD_DATE=\"$addDateSec\">${escapeHtml(title)}</A>")
            val desc = reel.metaDescription?.trim().orEmpty()
            if (desc.isNotEmpty()) {
                sb.appendLine("        <DD>${escapeHtml(desc)}")
            }
        }
        sb.appendLine("    </DL><p>")
    }

    internal fun escapeHtml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}
