package com.reelreminder.app.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderHealthEvaluatorTest {

    @Test
    fun allChecksPassWhenSystemAllowsEverything() {
        val report = ReminderHealthEvaluator.evaluate(
            ReminderHealthInput(
                notificationsEnabled = true,
                channelEnabled = true,
                exactAlarmsAllowed = true,
                ignoringBatteryOptimizations = true,
                backgroundRestricted = false,
                activeScheduledCount = 3
            )
        )
        assertTrue(report.allHealthy)
        assertEquals(0, report.issueCount)
        assertEquals(5, report.checks.size)
        assertTrue(report.checks.all { it.ok })
    }

    @Test
    fun reportsEachMissingPermissionOrRestrictionClearly() {
        val report = ReminderHealthEvaluator.evaluate(
            ReminderHealthInput(
                notificationsEnabled = false,
                channelEnabled = false,
                exactAlarmsAllowed = false,
                ignoringBatteryOptimizations = false,
                backgroundRestricted = true,
                activeScheduledCount = 2
            )
        )
        assertFalse(report.allHealthy)
        assertEquals(5, report.issueCount)
        assertEquals(
            listOf(
                HealthAction.NOTIFICATIONS,
                HealthAction.CHANNEL,
                HealthAction.EXACT_ALARM,
                HealthAction.BATTERY,
                HealthAction.BACKGROUND
            ),
            report.checks.filter { !it.ok }.map { it.action }
        )
    }

    @Test
    fun batteryAndExactAlarmFailIndependently() {
        val report = ReminderHealthEvaluator.evaluate(
            ReminderHealthInput(
                notificationsEnabled = true,
                channelEnabled = true,
                exactAlarmsAllowed = false,
                ignoringBatteryOptimizations = false,
                backgroundRestricted = false,
                activeScheduledCount = 1
            )
        )
        assertFalse(report.allHealthy)
        assertEquals(2, report.issueCount)
        assertEquals(HealthStatus.WARN, report.checks.first { it.action == HealthAction.BATTERY }.status)
        assertEquals(HealthStatus.FAIL, report.checks.first { it.action == HealthAction.EXACT_ALARM }.status)
    }
}
