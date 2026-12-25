package com.reelreminder.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugVisibilityPolicyTest {

    @Test
    fun staysHiddenUntilSeventhTapThenUnlocks() {
        var taps = 0
        var unlocked = false
        for (i in 1..6) {
            val step = DebugVisibilityPolicy.onVersionTap(taps, unlocked)
            taps = step.tapCount
            unlocked = step.unlocked
            assertFalse("Must remain hidden at tap $i", step.unlocked)
            assertFalse("Must not trigger unlock at tap $i", step.justUnlocked)
            assertEquals(i, step.tapCount)
        }
        val seventh = DebugVisibilityPolicy.onVersionTap(taps, unlocked)
        assertTrue(seventh.unlocked)
        assertTrue(seventh.justUnlocked)
        assertEquals(0, seventh.tapCount)
    }

    @Test
    fun extraTapWhileUnlockedDoesNotRetrigger() {
        val step = DebugVisibilityPolicy.onVersionTap(currentTaps = 0, currentlyUnlocked = true)
        assertTrue(step.unlocked)
        assertFalse(step.justUnlocked)
        assertEquals(0, step.tapCount)
    }
}
