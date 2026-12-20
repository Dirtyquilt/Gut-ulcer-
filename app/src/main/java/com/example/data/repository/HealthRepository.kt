package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.BowelDao
import com.example.data.local.BowelEntry
import com.example.data.local.ContextDao
import com.example.data.local.DailyContext
import com.example.data.local.DailyUlcerLog
import com.example.data.local.GutUlcerDatabase
import com.example.data.local.MedicationRecord
import com.example.data.local.UlcerDao
import com.example.data.local.UlcerEntity
import com.example.data.local.UlcerFollowUp
import com.example.data.local.UlcerPhoto
import com.example.data.model.BowelPreset
import com.example.data.model.UlcerFollowUpStatus
import com.example.util.AppDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class AllHealthData(
    val bowelEntries: List<BowelEntry> = emptyList(),
    val dailyUlcerLogs: List<DailyUlcerLog> = emptyList(),
    val ulcers: List<UlcerEntity> = emptyList(),
    val followUps: List<UlcerFollowUp> = emptyList(),
    val photos: List<UlcerPhoto> = emptyList(),
    val contexts: List<DailyContext> = emptyList(),
    val medications: List<MedicationRecord> = emptyList()
)

class HealthRepository(
    private val database: GutUlcerDatabase
) {
    private val bowelDao: BowelDao = database.bowelDao()
    private val ulcerDao: UlcerDao = database.ulcerDao()
    private val contextDao: ContextDao = database.contextDao()

    val bowelEntries: Flow<List<BowelEntry>> = bowelDao.observeAll()
    val dailyUlcerLogs: Flow<List<DailyUlcerLog>> = ulcerDao.observeAllDailyLogs()
    val ulcers: Flow<List<UlcerEntity>> = ulcerDao.observeAllUlcers()
    val followUps: Flow<List<UlcerFollowUp>> = ulcerDao.observeAllFollowUps()
    val photos: Flow<List<UlcerPhoto>> = ulcerDao.observeAllPhotos()
    val contexts: Flow<List<DailyContext>> = contextDao.observeAllContexts()
    val medications: Flow<List<MedicationRecord>> = contextDao.observeAllMedications()

    val allData: Flow<AllHealthData> = combine(
        combine(bowelEntries, dailyUlcerLogs, ulcers) { b, d, u -> Triple(b, d, u) },
        combine(followUps, photos, contexts, medications) { f, p, c, m -> Quadruple(f, p, c, m) }
    ) { (b, d, u), (f, p, c, m) ->
        AllHealthData(
            bowelEntries = b,
            dailyUlcerLogs = d,
            ulcers = u,
            followUps = f,
            photos = p,
            contexts = c,
            medications = m
        )
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    suspend fun getSnapshot(): AllHealthData = AllHealthData(
        bowelEntries = bowelDao.getAllOnce(),
        dailyUlcerLogs = ulcerDao.getAllDailyLogsOnce(),
        ulcers = ulcerDao.getAllUlcersOnce(),
        followUps = ulcerDao.getAllFollowUpsOnce(),
        photos = ulcerDao.getAllPhotosOnce(),
        contexts = contextDao.getAllContextsOnce(),
        medications = contextDao.getAllMedicationsOnce()
    )

    // Bowel operations
    suspend fun logBowelPreset(
        dateIso: String,
        timeSlot: String,
        preset: BowelPreset,
        quantity: String? = preset.defaultQuantity,
        bristolType: Int? = preset.defaultBristol,
        satisfaction: Int? = preset.defaultSatisfaction,
        straining: String? = preset.defaultStraining,
        incompleteEvacuation: Boolean? = preset.defaultIncomplete,
        bloating: Int? = null,
        abdominalDiscomfort: Int? = null,
        painDuringDefecation: Boolean? = null,
        notes: String? = null
    ): Long {
        val date = AppDate.parseOrToday(dateIso)
        val ts = AppDate.timestampForDateAndSlot(date, timeSlot)
        val entry = BowelEntry(
            dateIso = dateIso,
            timestampMillis = ts,
            timeSlot = timeSlot,
            preset = preset.key,
            isNoBm = preset.isNoBm,
            quantity = if (preset.isNoBm) null else quantity,
            bristolType = if (preset.isNoBm) null else bristolType,
            satisfaction = if (preset.isNoBm) null else satisfaction,
            straining = if (preset.isNoBm) null else straining,
            incompleteEvacuation = if (preset.isNoBm) null else incompleteEvacuation,
            bloating = bloating,
            abdominalDiscomfort = abdominalDiscomfort,
            painDuringDefecation = if (preset.isNoBm) null else painDuringDefecation,
            notes = notes?.takeIf { it.isNotBlank() }
        )
        return bowelDao.insert(entry)
    }

    suspend fun saveBowelEntry(entry: BowelEntry): Long = bowelDao.insert(entry)

    suspend fun updateBowelEntry(entry: BowelEntry) = bowelDao.update(entry)

    suspend fun deleteBowelEntry(entry: BowelEntry) = bowelDao.delete(entry)

    // Daily ulcer assessment
    suspend fun saveDailyUlcerLog(log: DailyUlcerLog) = ulcerDao.upsertDailyLog(log)

    suspend fun deleteDailyUlcerLog(dateIso: String) = ulcerDao.deleteDailyLog(dateIso)

    // Individual ulcers
    suspend fun nextUlcerCode(): String {
        val existing = ulcerDao.getAllUlcersOnce()
        val count = existing.size
        return generateUlcerCode(count)
    }

    suspend fun addNewUlcer(
        location: String,
        appearedDateIso: String,
        diameterMm: Double?,
        initialPain: Int,
        initialSeverity: String,
        description: String?,
        photoPath: String?
    ): Long {
        return database.withTransaction {
            val code = nextUlcerCode()
            val id = ulcerDao.insertUlcer(
                UlcerEntity(
                    code = code,
                    location = location,
                    appearedDateIso = appearedDateIso,
                    initialDiameterMm = diameterMm,
                    currentDiameterMm = diameterMm,
                    initialPain = initialPain,
                    currentPain = initialPain,
                    initialSeverity = initialSeverity,
                    description = description?.takeIf { it.isNotBlank() },
                    isActive = true
                )
            )
            if (!photoPath.isNullOrBlank()) {
                ulcerDao.insertPhoto(
                    UlcerPhoto(
                        ulcerId = id,
                        dateIso = appearedDateIso,
                        timestampMillis = System.currentTimeMillis(),
                        localFilePath = photoPath,
                        caption = "Initial photo"
                    )
                )
            }
            id
        }
    }

    suspend fun updateUlcer(ulcer: UlcerEntity) = ulcerDao.updateUlcer(ulcer)

    suspend fun deleteUlcer(ulcer: UlcerEntity) = ulcerDao.deleteUlcer(ulcer)

    suspend fun logUlcerFollowUp(
        ulcerId: Long,
        dateIso: String,
        status: UlcerFollowUpStatus,
        pain: Int? = null,
        diameterMm: Double? = null,
        notes: String? = null
    ) {
        database.withTransaction {
            val ulcer = ulcerDao.getUlcerById(ulcerId) ?: return@withTransaction
            ulcerDao.insertFollowUp(
                UlcerFollowUp(
                    ulcerId = ulcerId,
                    dateIso = dateIso,
                    timestampMillis = AppDate.timestampForDateAndSlot(AppDate.parseOrToday(dateIso), "NIGHT"),
                    status = status.key,
                    pain = pain,
                    diameterMm = diameterMm,
                    notes = notes?.takeIf { it.isNotBlank() }
                )
            )
            val isHealed = status == UlcerFollowUpStatus.HEALED
            ulcerDao.updateUlcer(
                ulcer.copy(
                    currentPain = if (isHealed) 0 else (pain ?: ulcer.currentPain),
                    currentDiameterMm = diameterMm ?: ulcer.currentDiameterMm,
                    isActive = !isHealed,
                    healedDateIso = if (isHealed) dateIso else null
                )
            )
        }
    }

    suspend fun reopenUlcer(ulcerId: Long) {
        val ulcer = ulcerDao.getUlcerById(ulcerId) ?: return
        ulcerDao.updateUlcer(ulcer.copy(isActive = true, healedDateIso = null))
    }

    suspend fun deleteFollowUp(followUp: UlcerFollowUp) = ulcerDao.deleteFollowUp(followUp)

    suspend fun addUlcerPhoto(ulcerId: Long, dateIso: String, localPath: String, caption: String?) {
        ulcerDao.insertPhoto(
            UlcerPhoto(
                ulcerId = ulcerId,
                dateIso = dateIso,
                timestampMillis = System.currentTimeMillis(),
                localFilePath = localPath,
                caption = caption?.takeIf { it.isNotBlank() }
            )
        )
    }

    suspend fun deleteUlcerPhoto(photo: UlcerPhoto) = ulcerDao.deletePhoto(photo)

    // Contextual variables
    suspend fun saveDailyContext(context: DailyContext) = contextDao.upsertContext(context)

    suspend fun getDailyContextOnce(dateIso: String): DailyContext? = contextDao.getContextOnce(dateIso)

    suspend fun deleteDailyContext(dateIso: String) = contextDao.deleteContext(dateIso)

    /**
     * Evening check-in fills missing summary information WITHOUT overwriting detailed entries.
     */
    suspend fun saveEveningCheckIn(
        dateIso: String,
        bowelStatus: String,
        ulcerStatus: String,
        unusualEvent: String,
        notes: String?
    ) {
        database.withTransaction {
            val existingCtx = contextDao.getContextOnce(dateIso)
            val mergedNotes = listOfNotNull(existingCtx?.notes?.takeIf { it.isNotBlank() }, notes?.takeIf { it.isNotBlank() })
                .distinct()
                .joinToString("\n")
                .takeIf { it.isNotBlank() }
            contextDao.upsertContext(
                (existingCtx ?: DailyContext(dateIso = dateIso, updatedAtMillis = System.currentTimeMillis())).copy(
                    updatedAtMillis = System.currentTimeMillis(),
                    eveningBowelSummary = bowelStatus,
                    eveningUlcerSummary = ulcerStatus,
                    eveningUnusualEvent = unusualEvent,
                    notes = mergedNotes
                )
            )

            // Only create fallback explicit bowel record if NO bowel records exist for that day
            val existingBowel = bowelDao.getByDateOnce(dateIso)
            if (existingBowel.isEmpty() && bowelStatus == "NO_BM") {
                bowelDao.insert(
                    BowelEntry(
                        dateIso = dateIso,
                        timestampMillis = AppDate.timestampForDateAndSlot(AppDate.parseOrToday(dateIso), "NIGHT"),
                        timeSlot = "NIGHT",
                        preset = BowelPreset.NO_BM.key,
                        isNoBm = true,
                        notes = "Recorded via evening check-in",
                        fromEveningCheckIn = true
                    )
                )
            }

            // Only fill daily ulcer summary if NO detailed daily ulcer log exists yet
            val existingUlcerLog = ulcerDao.getDailyLogOnce(dateIso)
            if (existingUlcerLog == null) {
                val activeCount = if (ulcerStatus == "NO_ULCERS") {
                    0
                } else {
                    maxOf(1, ulcerDao.getAllUlcersOnce().count { it.isActive })
                }
                val severity = when (ulcerStatus) {
                    "NO_ULCERS" -> "NONE"
                    "IMPROVED" -> "MILD"
                    "WORSENED", "NEW_ULCERS" -> "MODERATE"
                    else -> "MILD"
                }
                val pain = when (ulcerStatus) {
                    "NO_ULCERS" -> 0
                    "IMPROVED" -> 2
                    "WORSENED", "NEW_ULCERS" -> 5
                    else -> 3
                }
                ulcerDao.upsertDailyLog(
                    DailyUlcerLog(
                        dateIso = dateIso,
                        timestampMillis = System.currentTimeMillis(),
                        activeUlcerCount = activeCount.coerceAtMost(4),
                        exactCountKnown = ulcerStatus == "NO_ULCERS",
                        overallPain = pain,
                        overallSeverity = severity,
                        changeFromYesterday = ulcerStatus,
                        notes = "Recorded via evening check-in",
                        fromEveningCheckIn = true
                    )
                )
            }
        }
    }

    // Medications & Supplements
    suspend fun saveMedication(record: MedicationRecord): Long = contextDao.insertMedication(record)

    suspend fun updateMedication(record: MedicationRecord) = contextDao.updateMedication(record)

    suspend fun deleteMedication(record: MedicationRecord) = contextDao.deleteMedication(record)

    // Restore complete dataset from backup
    suspend fun replaceAllData(data: AllHealthData) {
        database.withTransaction {
            bowelDao.deleteAll()
            ulcerDao.deleteAllFollowUps()
            ulcerDao.deleteAllPhotos()
            ulcerDao.deleteAllUlcers()
            ulcerDao.deleteAllDailyLogs()
            contextDao.deleteAllContexts()
            contextDao.deleteAllMedications()

            bowelDao.insertAll(data.bowelEntries)
            ulcerDao.insertAllDailyLogs(data.dailyUlcerLogs)
            ulcerDao.insertAllUlcers(data.ulcers)
            ulcerDao.insertAllFollowUps(data.followUps)
            ulcerDao.insertAllPhotos(data.photos)
            contextDao.insertAllContexts(data.contexts)
            contextDao.insertAllMedications(data.medications)
        }
    }

    suspend fun clearAllData() {
        database.withTransaction {
            bowelDao.deleteAll()
            ulcerDao.deleteAllFollowUps()
            ulcerDao.deleteAllPhotos()
            ulcerDao.deleteAllUlcers()
            ulcerDao.deleteAllDailyLogs()
            contextDao.deleteAllContexts()
            contextDao.deleteAllMedications()
        }
    }

    companion object {
        fun generateUlcerCode(indexZeroBased: Int): String {
            var n = indexZeroBased
            val letters = StringBuilder()
            do {
                letters.insert(0, ('A' + (n % 26)))
                n = n / 26 - 1
            } while (n >= 0)
            return "Ulcer $letters"
        }
    }
}
