package com.reelreminder.app.util

import com.reelreminder.app.data.Category
import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun roundTripsCategoriesAndReelsWithRepeatAndEndFields() {
        val categories = listOf(
            Category(id = 1L, name = "Morning", gradientStart = "#0891b2", gradientEnd = "#155e75", isDefault = true),
            Category(id = 5L, name = "Workouts", gradientStart = "#0e7490", gradientEnd = "#164e63", isDefault = false)
        )
        val reels = listOf(
            Reel(
                id = 10L,
                url = "https://www.instagram.com/reel/AbCdE12345/",
                note = "Core drill",
                categoryId = 5L,
                scheduleType = ScheduleType.CUSTOM,
                time = "06:45",
                daysOfWeek = "",
                nextTriggerAt = 1796000000000L,
                done = false,
                paused = true,
                repeatInterval = 5,
                repeatUnit = RepeatUnit.YEARS,
                endType = EndType.AFTER_COUNT,
                endDateIso = "2036-01-01",
                endAfterCount = 4
            )
        )

        val json = BackupCodec.encode(categories, reels)
        val decoded = BackupCodec.decode(json)

        assertNotNull(decoded)
        assertEquals(2, decoded!!.categories.size)
        assertEquals("Workouts", decoded.categories[1].name)
        assertEquals(1, decoded.reels.size)
        val r = decoded.reels[0]
        assertEquals("https://www.instagram.com/reel/AbCdE12345/", r.url)
        assertEquals("Core drill", r.note)
        assertEquals(5L, r.categoryId)
        assertEquals(ScheduleType.CUSTOM, r.scheduleType)
        assertEquals("06:45", r.time)
        assertTrue(r.paused)
        assertEquals(5, r.repeatInterval)
        assertEquals(RepeatUnit.YEARS, r.repeatUnit)
        assertEquals(EndType.AFTER_COUNT, r.endType)
        assertEquals("2036-01-01", r.endDateIso)
        assertEquals(4, r.endAfterCount)
    }

    @Test
    fun decodeReturnsNullOnInvalidJson() {
        assertNull(BackupCodec.decode("{not valid json"))
        assertNull(BackupCodec.decode(""))
    }

    @Test
    fun decodeCoercesInvalidIntervalAndUnknownEnumsSafely() {
        val json = """
            {
              "version": 1,
              "categories": [],
              "reels": [
                {
                  "url": "https://www.instagram.com/reel/Safe12345/",
                  "scheduleType": "UNKNOWN_TYPE",
                  "repeatInterval": 0,
                  "repeatUnit": "UNKNOWN_UNIT",
                  "endType": "UNKNOWN_END"
                }
              ]
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(json)
        assertNotNull(decoded)
        val r = decoded!!.reels.single()
        assertEquals(ScheduleType.ONCE, r.scheduleType)
        assertEquals(1, r.repeatInterval)
        assertEquals(RepeatUnit.DAYS, r.repeatUnit)
        assertEquals(EndType.NEVER, r.endType)
    }
}
