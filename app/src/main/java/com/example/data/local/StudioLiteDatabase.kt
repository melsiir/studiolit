// Declares the local Room database holding StudioLite traffic logs and custom domain rules.
package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TrafficLogEntity::class, DomainRuleEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class StudioLiteDatabase : RoomDatabase() {
    abstract fun studioLiteDao(): StudioLiteDao

    companion object {
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_traffic_logs_timestamp ON traffic_logs (timestamp)",
                )
            }
        }

        @Volatile
        private var instance: StudioLiteDatabase? = null

        fun getInstance(context: Context): StudioLiteDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioLiteDatabase::class.java,
                    "studiolite.db",
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
