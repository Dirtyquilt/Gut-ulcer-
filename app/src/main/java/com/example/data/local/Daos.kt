package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BowelDao {
    @Query("SELECT * FROM bowel_entries ORDER BY dateIso DESC, timestampMillis DESC")
    fun observeAll(): Flow<List<BowelEntry>>

    @Query("SELECT * FROM bowel_entries ORDER BY dateIso ASC, timestampMillis ASC")
    suspend fun getAllOnce(): List<BowelEntry>

    @Query("SELECT * FROM bowel_entries WHERE dateIso = :dateIso ORDER BY timestampMillis ASC")
    fun observeByDate(dateIso: String): Flow<List<BowelEntry>>

    @Query("SELECT * FROM bowel_entries WHERE dateIso = :dateIso")
    suspend fun getByDateOnce(dateIso: String): List<BowelEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: BowelEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<BowelEntry>)

    @Update
    suspend fun update(entry: BowelEntry)

    @Delete
    suspend fun delete(entry: BowelEntry)

    @Query("DELETE FROM bowel_entries")
    suspend fun deleteAll()
}

@Dao
interface UlcerDao {
    @Query("SELECT * FROM daily_ulcer_logs ORDER BY dateIso DESC")
    fun observeAllDailyLogs(): Flow<List<DailyUlcerLog>>

    @Query("SELECT * FROM daily_ulcer_logs ORDER BY dateIso ASC")
    suspend fun getAllDailyLogsOnce(): List<DailyUlcerLog>

    @Query("SELECT * FROM daily_ulcer_logs WHERE dateIso = :dateIso")
    suspend fun getDailyLogOnce(dateIso: String): DailyUlcerLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyLog(log: DailyUlcerLog)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDailyLogs(logs: List<DailyUlcerLog>)

    @Query("DELETE FROM daily_ulcer_logs WHERE dateIso = :dateIso")
    suspend fun deleteDailyLog(dateIso: String)

    @Query("DELETE FROM daily_ulcer_logs")
    suspend fun deleteAllDailyLogs()

    @Query("SELECT * FROM ulcers ORDER BY isActive DESC, appearedDateIso DESC, id DESC")
    fun observeAllUlcers(): Flow<List<UlcerEntity>>

    @Query("SELECT * FROM ulcers ORDER BY id ASC")
    suspend fun getAllUlcersOnce(): List<UlcerEntity>

    @Query("SELECT * FROM ulcers WHERE id = :id")
    suspend fun getUlcerById(id: Long): UlcerEntity?

    @Query("SELECT * FROM ulcers WHERE id = :id")
    fun observeUlcerById(id: Long): Flow<UlcerEntity?>

    @Query("SELECT COUNT(*) FROM ulcers")
    suspend fun countUlcers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUlcer(ulcer: UlcerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllUlcers(ulcers: List<UlcerEntity>)

    @Update
    suspend fun updateUlcer(ulcer: UlcerEntity)

    @Delete
    suspend fun deleteUlcer(ulcer: UlcerEntity)

    @Query("DELETE FROM ulcers")
    suspend fun deleteAllUlcers()

    @Query("SELECT * FROM ulcer_follow_ups ORDER BY dateIso DESC, timestampMillis DESC")
    fun observeAllFollowUps(): Flow<List<UlcerFollowUp>>

    @Query("SELECT * FROM ulcer_follow_ups ORDER BY dateIso ASC, timestampMillis ASC")
    suspend fun getAllFollowUpsOnce(): List<UlcerFollowUp>

    @Query("SELECT * FROM ulcer_follow_ups WHERE ulcerId = :ulcerId ORDER BY dateIso DESC, timestampMillis DESC")
    fun observeFollowUpsForUlcer(ulcerId: Long): Flow<List<UlcerFollowUp>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFollowUp(followUp: UlcerFollowUp): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllFollowUps(followUps: List<UlcerFollowUp>)

    @Delete
    suspend fun deleteFollowUp(followUp: UlcerFollowUp)

    @Query("DELETE FROM ulcer_follow_ups")
    suspend fun deleteAllFollowUps()

    @Query("SELECT * FROM ulcer_photos ORDER BY dateIso DESC, timestampMillis DESC")
    fun observeAllPhotos(): Flow<List<UlcerPhoto>>

    @Query("SELECT * FROM ulcer_photos ORDER BY dateIso ASC, timestampMillis ASC")
    suspend fun getAllPhotosOnce(): List<UlcerPhoto>

    @Query("SELECT * FROM ulcer_photos WHERE ulcerId = :ulcerId ORDER BY dateIso ASC, timestampMillis ASC")
    fun observePhotosForUlcer(ulcerId: Long): Flow<List<UlcerPhoto>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: UlcerPhoto): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPhotos(photos: List<UlcerPhoto>)

    @Delete
    suspend fun deletePhoto(photo: UlcerPhoto)

    @Query("DELETE FROM ulcer_photos")
    suspend fun deleteAllPhotos()
}

@Dao
interface ContextDao {
    @Query("SELECT * FROM daily_context ORDER BY dateIso DESC")
    fun observeAllContexts(): Flow<List<DailyContext>>

    @Query("SELECT * FROM daily_context ORDER BY dateIso ASC")
    suspend fun getAllContextsOnce(): List<DailyContext>

    @Query("SELECT * FROM daily_context WHERE dateIso = :dateIso")
    suspend fun getContextOnce(dateIso: String): DailyContext?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContext(context: DailyContext)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllContexts(contexts: List<DailyContext>)

    @Query("DELETE FROM daily_context WHERE dateIso = :dateIso")
    suspend fun deleteContext(dateIso: String)

    @Query("DELETE FROM daily_context")
    suspend fun deleteAllContexts()

    @Query("SELECT * FROM medications ORDER BY startDateIso DESC, id DESC")
    fun observeAllMedications(): Flow<List<MedicationRecord>>

    @Query("SELECT * FROM medications ORDER BY startDateIso ASC, id ASC")
    suspend fun getAllMedicationsOnce(): List<MedicationRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(record: MedicationRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMedications(records: List<MedicationRecord>)

    @Update
    suspend fun updateMedication(record: MedicationRecord)

    @Delete
    suspend fun deleteMedication(record: MedicationRecord)

    @Query("DELETE FROM medications")
    suspend fun deleteAllMedications()
}
