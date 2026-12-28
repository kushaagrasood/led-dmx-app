package com.kushaagra.leddmx.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteModeDao {
    @Query("SELECT modeCode FROM favorite_modes ORDER BY addedAtMs DESC")
    fun observeFavoriteCodes(): Flow<List<Int>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_modes WHERE modeCode = :code)")
    suspend fun isFavorite(code: Int): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteModeEntity)

    @Query("DELETE FROM favorite_modes WHERE modeCode = :code")
    suspend fun delete(code: Int)
}
