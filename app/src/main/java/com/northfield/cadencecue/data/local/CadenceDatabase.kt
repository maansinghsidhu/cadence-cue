package com.northfield.cadencecue.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import java.util.concurrent.ConcurrentHashMap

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
        private val instances = ConcurrentHashMap<String, CadenceDatabase>()

        fun getInstance(context: Context): CadenceDatabase {
            val appCtx = context.applicationContext
            val key = appCtx.getDatabasePath("cadence_cue.db").canonicalPath
            return instances[key] ?: synchronized(this) {
                instances[key] ?: Room.databaseBuilder(
                    appCtx,
                    CadenceDatabase::class.java,
                    "cadence_cue.db",
                ).build().also { instances[key] = it }
            }
        }
    }
}
