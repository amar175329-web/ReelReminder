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

    @Test
    fun importsV61ExportJsonFormatIntoV62WithSafeDefaults() {
        // Exact JSON shape emitted by v6.1 BackupCodec.encode() (commit 455e3c5):
        // omits v6.2 fields (createdAt, firedCount, remindEnabled, metaTitle/Author/Description/ThumbnailUrl/Source).
        val v61Json = """
            {
              "version": 1,
              "categories": [
                {
                  "id": 1,
                  "name": "Morning",
                  "gradientStart": "#0891b2",
                  "gradientEnd": "#155e75",
                  "isDefault": true
                },
                {
                  "id": 5,
                  "name": "Cooking",
                  "gradientStart": "#0d9488",
                  "gradientEnd": "#134e4a",
                  "isDefault": false
                }
              ],
              "reels": [
                {
                  "url": "https://www.instagram.com/reel/AbCdE12345/?igsh=tracking123",
                  "note": "Quick pasta",
                  "categoryId": 5,
                  "scheduleType": "DAILY",
                  "time": "08:30",
                  "daysOfWeek": "",
                  "nextTriggerAt": 1796000000000,
                  "done": false,
                  "paused": false,
                  "repeatInterval": 1,
                  "repeatUnit": "DAYS",
                  "endType": "NEVER"
                },
                {
                  "url": "https://www.instagram.com/reel/XyZ9876543/",
                  "note": "Yearly recap",
                  "categoryId": 1,
                  "scheduleType": "CUSTOM",
                  "time": "20:00",
                  "daysOfWeek": "",
                  "nextTriggerAt": 1796086400000,
                  "done": false,
                  "paused": true,
                  "repeatInterval": 5,
                  "repeatUnit": "YEARS",
                  "endType": "AFTER_COUNT",
                  "endDateIso": "2036-01-01",
                  "endAfterCount": 4
                },
                {
                  "url": "",
                  "note": "No link reminder",
                  "categoryId": 1,
                  "scheduleType": "ONCE",
                  "time": "09:15",
                  "daysOfWeek": "",
                  "nextTriggerAt": 1796090000000,
                  "done": true,
                  "paused": false,
                  "repeatInterval": 1,
                  "repeatUnit": "DAYS",
                  "endType": "ON_DATE",
                  "endDateIso": "2027-01-01",
                  "endAfterCount": null
                }
              ]
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(v61Json)
        assertNotNull(decoded)
        assertEquals(2, decoded!!.categories.size)
        assertEquals("Morning", decoded.categories[0].name)
        assertEquals(5L, decoded.categories[1].id)
        assertEquals("Cooking", decoded.categories[1].name)

        assertEquals(3, decoded.reels.size)

        // Tracking params stripped & v6.2 fields defaulted safely
        val pasta = decoded.reels[0]
        assertEquals("https://www.instagram.com/reel/AbCdE12345/", pasta.url)
        assertEquals("Quick pasta", pasta.note)
        assertEquals(5L, pasta.categoryId)
        assertEquals(ScheduleType.DAILY, pasta.scheduleType)
        assertEquals("08:30", pasta.time)
        assertTrue(pasta.remindEnabled)
        assertEquals(0, pasta.firedCount)
        assertTrue(pasta.createdAt > 0L)
        assertNull(pasta.metaTitle)
        assertNull(pasta.metaAuthor)
        assertNull(pasta.metaDescription)
        assertNull(pasta.metaThumbnailUrl)
        assertNull(pasta.metaSource)
        assertNull(pasta.endAfterCount)

        // Custom 5-year reel preserves repeat/end/paused fields
        val yearly = decoded.reels[1]
        assertEquals("https://www.instagram.com/reel/XyZ9876543/", yearly.url)
        assertTrue(yearly.paused)
        assertEquals(5, yearly.repeatInterval)
        assertEquals(RepeatUnit.YEARS, yearly.repeatUnit)
        assertEquals(EndType.AFTER_COUNT, yearly.endType)
        assertEquals("2036-01-01", yearly.endDateIso)
        assertEquals(4, yearly.endAfterCount)

        // Empty-link reel is preserved; explicit JSON null endAfterCount stays null
        val noLink = decoded.reels[2]
        assertEquals("", noLink.url)
        assertTrue(noLink.done)
        assertEquals(EndType.ON_DATE, noLink.endType)
        assertEquals("2027-01-01", noLink.endDateIso)
        assertNull(noLink.endAfterCount)

        // Re-importing the same v6.1 JSON against already-imported reels skips URL duplicates
        // while keeping empty-link reels distinct.
        val firstPass = DuplicateDetector.filterNonDuplicates(decoded.reels, emptyList())
        assertEquals(3, firstPass.uniqueReels.size)
        assertEquals(0, firstPass.skippedCount)

        val secondPass = DuplicateDetector.filterNonDuplicates(decoded.reels, firstPass.uniqueReels)
        assertEquals(1, secondPass.uniqueReels.size) // empty-link reel has no canonical URL key
        assertEquals(2, secondPass.skippedCount)
    }

    @Test
    fun roundTripsUniversalRecurrenceFieldsAndDropsCorruptRuleJson() {
        val rule = com.reelreminder.app.schedule.RecurrenceRule(
            type = com.reelreminder.app.schedule.RecurrenceRuleType.INTERVAL,
            intervalValue = 17,
            intervalUnit = RepeatUnit.SECONDS,
            timezone = "Asia/Kolkata",
            excludedDates = listOf("2026-12-31"),
            end = com.reelreminder.app.schedule.RecurrenceEnd(EndType.AFTER_COUNT, count = 10)
        )
        val ruleJson = com.reelreminder.app.schedule.RecurrenceCodec.encode(rule)
        val reel = Reel(
            id = 10L,
            url = "https://www.instagram.com/reel/RepeatRule1/",
            note = "Universal schedule",
            scheduleType = ScheduleType.CUSTOM,
            time = "20:00:15",
            repeatInterval = 17,
            repeatUnit = RepeatUnit.SECONDS,
            endType = EndType.AFTER_COUNT,
            endAfterCount = 10,
            recurrenceRuleJson = ruleJson,
            startAnchorAt = 1798315215000L,
            startZoneId = "Asia/Kolkata",
            lastOccurrenceAt = 1798315232000L
        )
        val json = BackupCodec.encode(emptyList(), listOf(reel))
        val decoded = BackupCodec.decode(json)!!
        assertEquals(1, decoded.reels.size)
        val r = decoded.reels[0]
        assertEquals("20:00:15", r.time)
        assertEquals(RepeatUnit.SECONDS, r.repeatUnit)
        assertEquals(17, r.repeatInterval)
        assertEquals(1798315215000L, r.startAnchorAt)
        assertEquals("Asia/Kolkata", r.startZoneId)
        assertEquals(1798315232000L, r.lastOccurrenceAt)
        assertEquals(rule, com.reelreminder.app.schedule.RecurrenceCodec.decode(r.recurrenceRuleJson))

        val corrupt = json.replace(
            org.json.JSONObject.quote(ruleJson),
            org.json.JSONObject.quote("{corrupt")
        )
        val decodedCorrupt = BackupCodec.decode(corrupt)!!
        assertNull(decodedCorrupt.reels[0].recurrenceRuleJson)
    }
}
