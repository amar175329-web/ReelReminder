package com.reelreminder.app.ui.components

/**
 * Shared layout dimensions guaranteeing scrollable screens (Today, Vault)
 * clear the floating bottom navigation pill on both gesture and 3-button nav.
 */
object LayoutMetrics {
    const val FLOATING_NAV_BOTTOM_GAP_DP = 16
    const val FLOATING_NAV_BUTTON_SIZE_DP = 60
    const val FLOATING_NAV_VERTICAL_PADDING_DP = 6
    const val FLOATING_NAV_BORDER_DP = 1

    const val FLOATING_NAV_TOTAL_HEIGHT_DP =
        FLOATING_NAV_BOTTOM_GAP_DP +
            FLOATING_NAV_BUTTON_SIZE_DP +
            (FLOATING_NAV_VERTICAL_PADDING_DP * 2) +
            (FLOATING_NAV_BORDER_DP * 2)

    const val MIN_SCROLL_CLEARANCE_DP = 48
    const val TODAY_BOTTOM_PADDING_DP = 184
    const val VAULT_BOTTOM_PADDING_DP = 196
}
