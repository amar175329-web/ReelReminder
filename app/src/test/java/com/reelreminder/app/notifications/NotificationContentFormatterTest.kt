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
    fun fallsBackToTimeForYourReelWhenNoteBlank() {
        val copy = NotificationContentFormatter.format(
            note = "   ",
            collectionName = "Motivation"
        )
        assertEquals("Time for your reel", copy.title)
        assertEquals("Motivation · Tap to open in Instagram", copy.body)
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
}
