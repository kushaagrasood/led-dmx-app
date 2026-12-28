package com.kushaagra.leddmx.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteModeEntity::class, ScheduleEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LedDmxDatabase : RoomDatabase() {
    abstract fun favoriteModeDao(): FavoriteModeDao
    abstract fun scheduleDao(): ScheduleDao

    companion object {
        private const val DB_NAME = "leddmx.db"

        @Volatile
        private var instance: LedDmxDatabase? = null

        fun getInstance(context: Context): LedDmxDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LedDmxDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
    }
}
