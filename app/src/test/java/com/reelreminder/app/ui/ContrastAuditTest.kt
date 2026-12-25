package com.reelreminder.app.ui

import com.reelreminder.app.data.Category
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue 45: Verifies WCAG 2.1 AA (>= 4.5:1) contrast ratios for text-bearing surfaces,
 * accent buttons, notification tint, and category poster gradients.
 */
class ContrastAuditTest {

    @Test
    fun whiteOnTealPrimaryFailsAaConfirmingFixIsRequired() {
        val ratio = contrastRatio("#FFFFFF", "#14B8A6")
        assertTrue("Expected #FFFFFF on #14B8A6 to fail AA (got $ratio)", ratio < 4.5)
        val darkPillRatio = contrastRatio("#0A7F86", "#1D3735")
        assertTrue("Expected #0A7F86 on dark chip #1D3735 to fail AA (got $darkPillRatio)", darkPillRatio < 4.5)
    }

    @Test
    fun actionButtonsAndNotificationTintPassAa() {
        val pairs = listOf(
            "#FFFFFF" to "#0A7F86", // TealDark button/action/notification
            "#FFFFFF" to "#0E7490", // Play / + gradient end
            "#FFFFFF" to "#0F766E", // Light tertiary
            "#04201F" to "#14B8A6", // Dark primary button
            "#04201F" to "#2DD4BF", // Dark tertiary
            "#082A29" to "#FFFFFF", // Light ink on white card/snackbar
            "#082A29" to "#F7FCFC", // Light ink on LightB1
            "#082A29" to "#E4F4F2", // Light ink on LightB2
            "#456567" to "#FFFFFF", // LightMute on white
            "#456567" to "#F7FCFC", // LightMute on LightB1
            "#456567" to "#E4F4F2", // LightMute on LightB2
            "#E8F8F6" to "#061615", // DarkInk on DarkB1
            "#E8F8F6" to "#0A2523", // DarkInk on DarkB2
            "#86A9A7" to "#061615", // DarkMute on DarkB1
            "#86A9A7" to "#0A2523", // DarkMute on DarkB2
            "#78350F" to "#FEF3C7", // Warning banner
            "#042F2E" to "#E6FFFA", // Clipboard banner title
            "#0A7F86" to "#E6FFFA", // Clipboard banner subtitle
            "#14B8A6" to "#0A2523", // Dark mode accent text on DarkB2 dialog/card
            "#14B8A6" to "#1D3735"  // Dark mode platform pill text on DarkChip
        )
        pairs.forEach { (fg, bg) ->
            val ratio = contrastRatio(fg, bg)
            assertTrue("Contrast $fg on $bg is %.2f:1 (< 4.5:1)".format(ratio), ratio >= 4.5)
        }
    }

    @Test
    fun whiteTextOnAllCategoryGradientsPassesAa() {
        val allHexes = Category.DEFAULT_CATEGORIES.flatMap { listOf(it.gradientStart, it.gradientEnd) } +
            Category.COOL_GRADIENT_PAIRS.flatMap { listOf(it.first, it.second) }
        allHexes.forEach { bg ->
            val ratio = contrastRatio("#FFFFFF", bg)
            assertTrue("White on category color $bg is %.2f:1 (< 4.5:1)".format(ratio), ratio >= 4.5)
        }
    }

    private fun contrastRatio(fgHex: String, bgHex: String): Double {
        val l1 = relativeLuminance(fgHex)
        val l2 = relativeLuminance(bgHex)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(hex: String): Double {
        val clean = hex.removePrefix("#")
        val r = channel(clean.substring(0, 2).toInt(16) / 255.0)
        val g = channel(clean.substring(2, 4).toInt(16) / 255.0)
        val b = channel(clean.substring(4, 6).toInt(16) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun channel(c: Double): Double =
        if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}
