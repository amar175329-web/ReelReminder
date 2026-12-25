package com.reelreminder.app.ui

import com.reelreminder.app.ui.components.LayoutMetrics
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutMetricsTest {

    @Test
    fun todayAndVaultBottomPaddingClearFloatingNav() {
        val requiredMin = LayoutMetrics.FLOATING_NAV_TOTAL_HEIGHT_DP + LayoutMetrics.MIN_SCROLL_CLEARANCE_DP
        assertTrue(
            "Today bottom padding (${LayoutMetrics.TODAY_BOTTOM_PADDING_DP}dp) must exceed floating nav + clearance (${requiredMin}dp)",
            LayoutMetrics.TODAY_BOTTOM_PADDING_DP >= requiredMin
        )
        assertTrue(
            "Vault bottom padding (${LayoutMetrics.VAULT_BOTTOM_PADDING_DP}dp) must exceed floating nav + clearance (${requiredMin}dp)",
            LayoutMetrics.VAULT_BOTTOM_PADDING_DP >= requiredMin
        )
    }

    @Test
    fun floatingAddButtonMeetsTouchTargetMinimum() {
        assertTrue(LayoutMetrics.FLOATING_NAV_BUTTON_SIZE_DP >= 48)
    }
}
