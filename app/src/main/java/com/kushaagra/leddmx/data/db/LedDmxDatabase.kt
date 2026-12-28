package com.kushaagra.leddmx.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FavoriteModeEntity::class, ScheduleEntity::class, QuickSceneEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class LedDmxDatabase : RoomDatabase() {
    abstract fun favoriteModeDao(): FavoriteModeDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun quickSceneDao(): QuickSceneDao

    companion object {
        private const val DB_NAME = "leddmx.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `quick_scenes` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`label` TEXT NOT NULL, " +
                        "`targetType` TEXT NOT NULL, " +
                        "`colorR` INTEGER NOT NULL, " +
                        "`colorG` INTEGER NOT NULL, " +
                        "`colorB` INTEGER NOT NULL, " +
                        "`brightness` INTEGER NOT NULL, " +
                        "`kelvin` INTEGER, " +
                        "`modeCode` INTEGER, " +
                        "`modeSpeed` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "`isBuiltIn` INTEGER NOT NULL" +
                        ")"
                )
            }
        }

        @Volatile
        private var instance: LedDmxDatabase? = null

        fun getInstance(context: Context): LedDmxDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LedDmxDatabase::class.java,
                    DB_NAME,
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
