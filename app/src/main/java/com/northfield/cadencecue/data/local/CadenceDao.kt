package com.northfield.cadencecue.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeechDao {
    @Query("SELECT * FROM speeches ORDER BY isFavorite DESC, updatedAtEpochMs DESC")
    fun observeSpeeches(): Flow<List<SpeechEntity>>

    @Query("SELECT * FROM speeches ORDER BY isFavorite DESC, updatedAtEpochMs DESC")
    suspend fun getAllSpeeches(): List<SpeechEntity>

    @Query("SELECT * FROM speeches WHERE id = :id LIMIT 1")
    suspend fun getSpeechById(id: String): SpeechEntity?

    @Upsert
    suspend fun upsertSpeech(speech: SpeechEntity)

    @Upsert
    suspend fun upsertSpeeches(speeches: List<SpeechEntity>)

    @Query("DELETE FROM speeches WHERE id = :speechId")
    suspend fun deleteSpeechById(speechId: String)
}

@Dao
interface TakeDao {
    @Query("SELECT * FROM rehearsal_takes ORDER BY recordedAtEpochMs DESC")
    fun observeAllTakes(): Flow<List<RehearsalTakeEntity>>

    @Query("SELECT * FROM rehearsal_takes WHERE speechId = :speechId ORDER BY recordedAtEpochMs DESC")
    fun observeTakesForSpeech(speechId: String): Flow<List<RehearsalTakeEntity>>

    @Query("SELECT * FROM rehearsal_takes ORDER BY recordedAtEpochMs DESC LIMIT 1")
    suspend fun getLatestTake(): RehearsalTakeEntity?

    @Query("SELECT * FROM rehearsal_takes ORDER BY recordedAtEpochMs DESC")
    suspend fun getAllTakes(): List<RehearsalTakeEntity>

    @Upsert
    suspend fun upsertTake(take: RehearsalTakeEntity)

    @Query("DELETE FROM rehearsal_takes WHERE id = :takeId")
    suspend fun deleteTakeById(takeId: String)

    @Query("SELECT * FROM filler_benchmarks ORDER BY totalOccurrences DESC")
    fun observeFillerBenchmarks(): Flow<List<FillerBenchmarkEntity>>

    @Query("SELECT * FROM filler_benchmarks ORDER BY totalOccurrences DESC")
    suspend fun getAllFillerBenchmarks(): List<FillerBenchmarkEntity>

    @Upsert
    suspend fun upsertFillerBenchmarks(items: List<FillerBenchmarkEntity>)
}
