package com.reelreminder.app.util

import com.reelreminder.app.data.Reel

data class DedupeResult(
    val uniqueReels: List<Reel>,
    val skippedCount: Int
)

/**
 * Phase C (#2): Canonical-URL duplicate detection for Add/Edit warning and duplicate-safe import.
 */
object DuplicateDetector {
    fun canonicalKey(rawUrl: String?): String? =
        LinkParser.parse(rawUrl)?.canonicalUrl

    fun findDuplicate(
        candidateUrl: String?,
        existingReels: List<Reel>,
        excludeReelId: Long? = null
    ): Reel? {
        val key = canonicalKey(candidateUrl) ?: return null
        return existingReels.firstOrNull { reel ->
            (excludeReelId == null || reel.id != excludeReelId) &&
                canonicalKey(reel.url) == key
        }
    }

    fun filterNonDuplicates(
        importedReels: List<Reel>,
        existingReels: List<Reel>
    ): DedupeResult {
        val seenKeys = existingReels.mapNotNull { canonicalKey(it.url) }.toMutableSet()
        val unique = mutableListOf<Reel>()
        var skipped = 0
        importedReels.forEach { reel ->
            val key = canonicalKey(reel.url)
            if (key != null && key in seenKeys) {
                skipped++
            } else {
                if (key != null) seenKeys.add(key)
                unique.add(reel)
            }
        }
        return DedupeResult(uniqueReels = unique, skippedCount = skipped)
    }
}
