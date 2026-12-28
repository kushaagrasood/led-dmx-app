package com.kushaagra.leddmx.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val actionCode: Int,
    val daysBitmask: Int,
    val isEnabled: Boolean,
)
