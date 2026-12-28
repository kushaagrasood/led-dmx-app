package com.kushaagra.leddmx.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_modes")
data class FavoriteModeEntity(
    @PrimaryKey val modeCode: Int,
    val addedAtMs: Long,
)
