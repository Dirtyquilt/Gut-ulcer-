package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BowelEntry::class,
        DailyUlcerLog::class,
        UlcerEntity::class,
        UlcerFollowUp::class,
        UlcerPhoto::class,
        DailyContext::class,
        MedicationRecord::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GutUlcerDatabase : RoomDatabase() {
    abstract fun bowelDao(): BowelDao
    abstract fun ulcerDao(): UlcerDao
    abstract fun contextDao(): ContextDao

    companion object {
        @Volatile
        private var INSTANCE: GutUlcerDatabase? = null

        fun getInstance(context: Context): GutUlcerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GutUlcerDatabase::class.java,
                    "gut_ulcer_tracker.db"
                )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
