package com.kushaagra.leddmx.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface QuickSceneDao {
    @Query("SELECT * FROM quick_scenes ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<QuickSceneEntity>>

    @Query("SELECT COUNT(*) FROM quick_scenes")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM quick_scenes")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: QuickSceneEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<QuickSceneEntity>)

    @Query("DELETE FROM quick_scenes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM quick_scenes")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(entities: List<QuickSceneEntity>) {
        deleteAll()
        insertAll(entities)
    }
}
