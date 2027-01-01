// Declares the local Room database holding StudioLite traffic logs and custom domain rules.
package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrafficLogEntity::class, DomainRuleEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class StudioLiteDatabase : RoomDatabase() {
    abstract fun studioLiteDao(): StudioLiteDao

    companion object {
        @Volatile
        private var instance: StudioLiteDatabase? = null

        fun getInstance(context: Context): StudioLiteDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioLiteDatabase::class.java,
                    "studiolite.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
        }
    }
}
