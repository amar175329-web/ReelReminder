package com.reelreminder.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NotificationContentFormatterTest {

    @Test
    fun usesNoteAndCollectionNameAndNeverShowsRawUrl() {
        val copy = NotificationContentFormatter.format(
            note = "Morning mobility routine",
            collectionName = "Morning"
        )
        assertEquals("Morning mobility routine", copy.title)
        assertEquals("Morning · Tap to open in Instagram", copy.body)
        assertFalse(copy.title.contains("http"))
        assertFalse(copy.body.contains("http"))
        assertFalse(copy.body.contains("instagram.com"))
    }

    @Test
    fun fallsBackToTimeForYourSavedLinkWhenNoteBlank() {
        val copy = NotificationContentFormatter.format(
            note = "   ",
            collectionName = "Motivation"
        )
        assertEquals("Time for your saved link", copy.title)
        assertEquals("Motivation · Tap to open in Instagram", copy.body)
    }

    @Test
    fun formatsYouTubeAndGenericLinksCleanly() {
        val yt = NotificationContentFormatter.format("Guitar tutorial", "Study", "YouTube")
        assertEquals("Study · Tap to open in YouTube", yt.body)
        val web = NotificationContentFormatter.format("Docs page", null, "Link")
        assertEquals("Tap to open link", web.body)
    }

    @Test
    fun omitsCollectionPrefixWhenCollectionBlank() {
        val copy = NotificationContentFormatter.format(
            note = "Study tip",
            collectionName = null
        )
        assertEquals("Study tip", copy.title)
        assertEquals("Tap to open in Instagram", copy.body)
    }

    @Test
    fun prefixesMissedCountWhenMultipleOccurrencesRolledUp() {
        val copy = NotificationContentFormatter.format(
            note = "Hydrate",
            collectionName = "Health",
            missedCount = 3
        )
        assertEquals("Missed 3 occurrences · Health · Tap to open in Instagram", copy.body)
        assertFalse(copy.body.contains("http"))
    }
}
