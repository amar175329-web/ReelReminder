package com.reelreminder.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DeletedItemDao {
    @Query("SELECT * FROM deleted_items ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<DeletedItem>>

    @Query("SELECT * FROM deleted_items")
    suspend fun getAll(): List<DeletedItem>

    @Query("SELECT * FROM deleted_items WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): DeletedItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DeletedItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DeletedItem>)

    @Query("DELETE FROM deleted_items WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM deleted_items WHERE entityType = :entityType AND legacyKey = :legacyKey")
    suspend fun deleteByLegacyKey(entityType: String, legacyKey: String)

    @Query("DELETE FROM deleted_items")
    suspend fun deleteAll()
}
