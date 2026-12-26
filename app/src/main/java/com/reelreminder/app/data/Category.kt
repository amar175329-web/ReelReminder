package com.reelreminder.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val gradientStart: String,
    val gradientEnd: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf(
            Category(id = 1L, name = "Morning", gradientStart = "#0e7490", gradientEnd = "#155e75", isDefault = true, createdAt = 0L, syncId = "default-cat-1", updatedAt = 0L),
            Category(id = 2L, name = "Motivation", gradientStart = "#0f766e", gradientEnd = "#134e4a", isDefault = true, createdAt = 0L, syncId = "default-cat-2", updatedAt = 0L),
            Category(id = 3L, name = "Evening", gradientStart = "#2563eb", gradientEnd = "#1e3a8a", isDefault = true, createdAt = 0L, syncId = "default-cat-3", updatedAt = 0L),
            Category(id = 4L, name = "Study", gradientStart = "#047857", gradientEnd = "#064e3b", isDefault = true, createdAt = 0L, syncId = "default-cat-4", updatedAt = 0L)
        )

        val COOL_GRADIENT_PAIRS = listOf(
            "#0e7490" to "#164e63",
            "#0369a1" to "#0c4a6e",
            "#15803d" to "#14532d",
            "#047857" to "#064e3b",
            "#1d4ed8" to "#1e3a8a",
            "#0f766e" to "#115e59"
        )

        fun nextGradientPair(existingCount: Int): Pair<String, String> {
            return COOL_GRADIENT_PAIRS[existingCount % COOL_GRADIENT_PAIRS.size]
        }
    }
}
