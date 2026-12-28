package com.kushaagra.leddmx.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quick_scenes")
data class QuickSceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val targetType: String,
    val colorR: Int,
    val colorG: Int,
    val colorB: Int,
    val brightness: Int,
    val kelvin: Int?,
    val modeCode: Int?,
    val modeSpeed: Int,
    val sortOrder: Int,
    val isBuiltIn: Boolean,
)
