package com.reelreminder.app.util

import com.reelreminder.app.alarm.AlarmScheduler
import com.reelreminder.app.notifications.NotificationHelper
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Task 3 Round 1 regression tests covering cover-loss protection on Cancel,
 * BootReceiver / rescheduleAll expired-reminder cleanup, Notification requestCode
 * parity, 48dp poster options touch target, dark-mode contrast, honest copy,
 * and CrashLogActivity window insets + dark mode.
 */
class Task3Round1Test {

    private fun readSource(relativePath: String): String {
        val fromModule = File(relativePath)
        val file = if (fromModule.isFile) fromModule else File("app/$relativePath")
        return file.readText()
    }

    @Test
    fun notificationRequestCodeMatchesAlarmSchedulerForLargeIds() {
        val largeId = (1L shl 35) + 42L
        val spec = NotificationHelper.buildPlayerIntentSpec(largeId)
        assertEquals(AlarmScheduler.requestCode(largeId), spec.requestCode)
    }

    @Test
    fun addReelSheetDoesNotDeleteCoverFileBeforeSave() {
        val sheet = readSource("src/main/java/com/reelreminder/app/ui/schedule/AddReelSheet.kt")
        assertFalse(
            "AddReelSheet must never call CoverStorage.deleteFile immediately on Remove — Cancel would lose the user's cover!",
            sheet.contains("CoverStorage.deleteFile(")
        )
        val vm = readSource("src/main/java/com/reelreminder/app/ui/schedule/ScheduleViewModel.kt")
        assertTrue(vm.contains("originalCoverUri"))
        assertTrue(vm.contains("discardUnsavedCovers"))
    }

    @Test
    fun bootReceiverAndRescheduleAllMarkExpiredRemindersDone() {
        val boot = readSource("src/main/java/com/reelreminder/app/alarm/BootReceiver.kt")
        assertTrue(
            "BootReceiver must mark expired reminders done without logging watch",
            boot.contains("markFiredOnce(reel.id)") ||
                (boot.contains("recordOccurrenceAndNext(") && boot.contains("done = true"))
        )
        val vm = readSource("src/main/java/com/reelreminder/app/ui/AppViewModel.kt")
        assertTrue("AppViewModel.rescheduleAll must call markFiredOnce when next <= 0L", vm.contains("markFiredOnce(reel.id)"))
    }

    @Test
    fun darkModeAccentAndTouchTargetGuards() {
        val nav = readSource("src/main/java/com/reelreminder/app/ui/components/FloatingNav.kt")
        assertTrue(nav.contains("if (isDark) TealPrimary else TealDark"))
        val stats = readSource("src/main/java/com/reelreminder/app/ui/stats/StatsSheet.kt")
        assertTrue(stats.contains("if (isDark) TealPrimary else TealDark"))
        val poster = readSource("src/main/java/com/reelreminder/app/ui/components/Poster.kt")
        assertTrue("Poster 3-dot button must have 48dp touch target", poster.contains(".size(48.dp)"))
        val sheet = readSource("src/main/java/com/reelreminder/app/ui/schedule/AddReelSheet.kt")
        assertFalse("Date/Time pickers must follow current Dark/Light theme", sheet.contains("ReelReminderTheme(themeMode = ThemeMode.LIGHT)"))
    }

    @Test
    fun stringsAndCrashLogSupportMultiPlatformAndInsets() {
        val strings = readSource("src/main/res/values/strings.xml")
        assertFalse(strings.contains("Only Instagram links work here"))
        assertFalse(strings.contains("Only Instagram links (reels, posts, tv)"))
        val crash = readSource("src/main/java/com/reelreminder/app/CrashLogActivity.kt")
        assertTrue(crash.contains("setOnApplyWindowInsetsListener"))
        assertTrue(crash.contains("DebugPrefs.getThemeMode"))
    }
}
