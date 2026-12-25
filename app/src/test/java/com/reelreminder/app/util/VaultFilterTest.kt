package com.reelreminder.app.util

import com.reelreminder.app.data.Reel
import org.junit.Assert.assertEquals
import org.junit.Test

class VaultFilterTest {

    private val reels = listOf(
        Reel(
            id = 1L,
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            note = "Morning mobility routine",
            metaTitle = "10 Min Stretch",
            metaAuthor = "FitCoach",
            metaDescription = "Quick neck and back stretch",
            remindEnabled = true,
            done = false
        ),
        Reel(
            id = 2L,
            url = "https://x.com/alice/status/1234567890",
            note = "Android Compose tips",
            metaDescription = "Keep state hoisted cleanly",
            remindEnabled = false,
            done = false
        ),
        Reel(
            id = 3L,
            url = "https://www.instagram.com/reel/AbCdE12345/",
            note = "Pasta recipe",
            remindEnabled = true,
            done = true
        )
    )

    @Test
    fun filtersByKeywordAcrossNoteMetadataAndPlatform() {
        assertEquals(listOf(1L), VaultFilter.filter(reels, "stretch").map { it.id })
        assertEquals(listOf(1L), VaultFilter.filter(reels, "fitcoach").map { it.id })
        assertEquals(listOf(2L), VaultFilter.filter(reels, "hoisted").map { it.id })
        assertEquals(listOf(3L), VaultFilter.filter(reels, "instagram").map { it.id })
        assertEquals(listOf(1L, 2L, 3L), VaultFilter.filter(reels, "   ").map { it.id })
    }

    @Test
    fun filtersByStatusAndPlatform() {
        assertEquals(listOf(1L), VaultFilter.filter(reels, "", VaultStatusFilter.ACTIVE).map { it.id })
        assertEquals(listOf(2L), VaultFilter.filter(reels, "", VaultStatusFilter.SAVED_ONLY).map { it.id })
        assertEquals(listOf(3L), VaultFilter.filter(reels, "", VaultStatusFilter.DONE).map { it.id })
        assertEquals(
            listOf(2L),
            VaultFilter.filter(reels, "", VaultStatusFilter.ALL, LinkPlatform.X).map { it.id }
        )
    }
}
