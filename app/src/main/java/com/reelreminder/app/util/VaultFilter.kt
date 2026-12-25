package com.reelreminder.app.util

import com.reelreminder.app.data.Reel

enum class VaultStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Reminders"),
    SAVED_ONLY("Saved only"),
    DONE("Done")
}

/**
 * Phase C (#1): Local-only search and status/platform filtering for Vault & collections.
 */
object VaultFilter {
    fun filter(
        reels: List<Reel>,
        query: String,
        status: VaultStatusFilter = VaultStatusFilter.ALL,
        platform: LinkPlatform? = null
    ): List<Reel> {
        val needle = query.trim().lowercase()
        return reels.filter { reel ->
            val statusMatch = when (status) {
                VaultStatusFilter.ALL -> true
                VaultStatusFilter.ACTIVE -> reel.remindEnabled && !reel.done
                VaultStatusFilter.SAVED_ONLY -> !reel.remindEnabled && !reel.done
                VaultStatusFilter.DONE -> reel.done
            }
            if (!statusMatch) return@filter false

            val detectedPlatform = LinkParser.detectPlatform(reel.url)
            if (platform != null && detectedPlatform != platform) return@filter false

            if (needle.isEmpty()) return@filter true

            val haystack = listOfNotNull(
                reel.note,
                reel.metaTitle,
                reel.metaAuthor,
                reel.metaDescription,
                reel.metaSource,
                detectedPlatform.label,
                LinkParser.parse(reel.url)?.host
            ).joinToString(" ").lowercase()

            haystack.contains(needle)
        }
    }
}
