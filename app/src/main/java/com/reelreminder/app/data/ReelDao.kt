package com.reelreminder.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReelDao {
    @Query(
        """
        SELECT * FROM reels
        ORDER BY done ASC, paused ASC, nextTriggerAt ASC, createdAt DESC
        """
    )
    fun observeAll(): Flow<List<Reel>>

    @Query(
        """
        SELECT * FROM reels
        WHERE categoryId = :categoryId
        ORDER BY done ASC, paused ASC, nextTriggerAt ASC, createdAt DESC
        """
    )
    fun observeByCategory(categoryId: Long): Flow<List<Reel>>

    @Query("SELECT * FROM reels WHERE categoryId = :categoryId")
    suspend fun getByCategory(categoryId: Long): List<Reel>

    @Query("SELECT * FROM reels WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Reel?

    @Query("SELECT * FROM reels WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): Reel?

    @Query("SELECT * FROM reels WHERE done = 0 AND paused = 0 AND remindEnabled = 1")
    suspend fun getActive(): List<Reel>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reel: Reel): Long

    @Update
    suspend fun update(reel: Reel)

    @Delete
    suspend fun delete(reel: Reel)

    @Query("UPDATE reels SET paused = :paused, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPaused(id: Long, paused: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE reels SET done = :done, nextTriggerAt = :nextTriggerAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean, nextTriggerAt: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE reels SET nextTriggerAt = :nextTriggerAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateNextTrigger(id: Long, nextTriggerAt: Long, updatedAt: Long = System.currentTimeMillis())

    @Query(
        """
        UPDATE reels
        SET lastOccurrenceAt = :lastOccurrenceAt,
            firedCount = :firedCount,
            nextTriggerAt = :nextTriggerAt,
            done = :done,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun recordOccurrenceAndNext(
        id: Long,
        lastOccurrenceAt: Long,
        firedCount: Int,
        nextTriggerAt: Long,
        done: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE reels
        SET metaTitle = :title,
            metaAuthor = :author,
            metaDescription = :description,
            metaThumbnailUrl = :thumbnailUrl,
            metaSource = :source,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateMetadata(
        id: Long,
        title: String?,
        author: String?,
        description: String?,
        thumbnailUrl: String?,
        source: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE reels SET categoryId = :newCategoryId, updatedAt = :updatedAt WHERE categoryId = :oldCategoryId")
    suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM reels WHERE categoryId = :categoryId")
    suspend fun deleteByCategory(categoryId: Long)

    @Query("DELETE FROM reels")
    suspend fun deleteAll()

    @Query("SELECT * FROM reels")
    suspend fun getAll(): List<Reel>
}
