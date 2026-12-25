package com.reelreminder.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryColorsTest {

    @Test
    fun noPurpleLavenderOrPinkInCategoryPalettes() {
        val forbidden = listOf("4338ca", "3730a3", "6650a4", "625b71", "7d5260", "eaddff", "e8def8", "ffd8e4", "fef7ff", "f3edf7")
        val allHexes = Category.DEFAULT_CATEGORIES.flatMap { listOf(it.gradientStart, it.gradientEnd) } +
            Category.COOL_GRADIENT_PAIRS.flatMap { listOf(it.first, it.second) }

        allHexes.forEach { hex ->
            val lower = hex.lowercase()
            assertTrue("Invalid hex $hex", lower.matches(Regex("^#[0-9a-f]{6}$")))
            forbidden.forEach { bad ->
                assertFalse("Forbidden purple/pink color $hex", lower.contains(bad))
            }
            val r = lower.substring(1, 3).toInt(16)
            val g = lower.substring(3, 5).toInt(16)
            val b = lower.substring(5, 7).toInt(16)
            // Ensure no pink/purple hue (where both R and B exceed G)
            assertFalse("Color $hex leans purple/pink (r=$r g=$g b=$b)", r > g + 10 && b > g + 10)
        }
    }
}
