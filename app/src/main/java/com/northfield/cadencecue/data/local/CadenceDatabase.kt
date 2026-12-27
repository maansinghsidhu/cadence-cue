package com.northfield.cadencecue.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SpeechEntity::class,
        RehearsalTakeEntity::class,
        FillerBenchmarkEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class CadenceDatabase : RoomDatabase() {
    abstract fun speechDao(): SpeechDao

    abstract fun takeDao(): TakeDao

    companion object {
        @Volatile
        private var instance: CadenceDatabase? = null

        fun getInstance(context: Context): CadenceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CadenceDatabase::class.java,
                    "cadence_cue.db",
                ).build().also { instance = it }
            }
    }
}
