package com.reelreminder.app.util

data class DebugUnlockStep(
    val tapCount: Int,
    val unlocked: Boolean,
    val justUnlocked: Boolean
)

/**
 * Issue 44: Keeps debug diagnostics and test tools hidden by default in consumer UI
 * (even on debug-signed pre-release APKs). Unlocked intentionally via 7 taps on the version footer.
 */
object DebugVisibilityPolicy {
    const val REQUIRED_TAPS = 7

    fun onVersionTap(currentTaps: Int, currentlyUnlocked: Boolean): DebugUnlockStep {
        if (currentlyUnlocked) {
            return DebugUnlockStep(tapCount = 0, unlocked = true, justUnlocked = false)
        }
        val next = currentTaps + 1
        return if (next >= REQUIRED_TAPS) {
            DebugUnlockStep(tapCount = 0, unlocked = true, justUnlocked = true)
        } else {
            DebugUnlockStep(tapCount = next, unlocked = false, justUnlocked = false)
        }
    }
}
