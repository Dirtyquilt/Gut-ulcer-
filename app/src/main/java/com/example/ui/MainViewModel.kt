package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.GutUlcerApp
import com.example.data.local.BowelEntry
import com.example.data.local.DailyContext
import com.example.data.local.DailyUlcerLog
import com.example.data.local.MedicationRecord
import com.example.data.local.UlcerEntity
import com.example.data.local.UlcerFollowUp
import com.example.data.local.UlcerPhoto
import com.example.data.model.BowelPreset
import com.example.data.model.UlcerFollowUpStatus
import com.example.data.preferences.UserPreferences
import com.example.data.repository.AllHealthData
import com.example.domain.AnalyticsEngine
import com.example.domain.DateRangePreset
import com.example.domain.FullAnalyticsReport
import com.example.domain.HypothesisAnalysisResult
import com.example.domain.HypothesisExposure
import com.example.domain.HypothesisOutcome
import com.example.export.BackupManager
import com.example.export.CsvExportManager
import com.example.export.PdfReportGenerator
import com.example.reminders.ReminderScheduler
import com.example.util.AppDate
import com.example.util.PhotoStorage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HypothesisQuery(
    val exposure: HypothesisExposure = HypothesisExposure.POOR_BOWEL,
    val outcome: HypothesisOutcome = HypothesisOutcome.ULCER_SEVERITY,
    val lagDays: Int = 2
)

data class RangeSelection(
    val preset: DateRangePreset = DateRangePreset.DAYS_30,
    val customStartIso: String? = null,
    val customEndIso: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GutUlcerApp
    private val repo = app.repository
    private val prefsRepo = app.preferencesRepository

    val allData: StateFlow<AllHealthData> = repo.allData.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AllHealthData()
    )

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences()
    )

    private val _selectedDateIso = MutableStateFlow(AppDate.today().toIso())
    val selectedDateIso: StateFlow<String> = _selectedDateIso.asStateFlow()

    private val _rangeSelection = MutableStateFlow(RangeSelection())
    val rangeSelection: StateFlow<RangeSelection> = _rangeSelection.asStateFlow()

    private val _hypothesisQuery = MutableStateFlow(HypothesisQuery())
    val hypothesisQuery: StateFlow<HypothesisQuery> = _hypothesisQuery.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _shareIntentEvent = MutableSharedFlow<Intent>(extraBufferCapacity = 4)
    val shareIntentEvent: SharedFlow<Intent> = _shareIntentEvent.asSharedFlow()

    val dashboardReport: StateFlow<FullAnalyticsReport> = combine(allData, preferences) { data, prefs ->
        val end = AppDate.today()
        val start = end.minusDays(6)
        AnalyticsEngine.analyze(
            data = data,
            rangeStartIso = start.toIso(),
            rangeEndIso = end.toIso(),
            poorBowelThreshold = prefs.poorBowelThreshold,
            episodeMinDays = prefs.episodeMinDays,
            episodeWindowDays = prefs.episodeWindowDays
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AnalyticsEngine.analyze(AllHealthData())
    )

    val analyticsReport: StateFlow<FullAnalyticsReport> = combine(
        allData,
        rangeSelection,
        preferences
    ) { data, range, prefs ->
        val today = AppDate.today()
        val (startIso, endIso) = when (range.preset) {
            DateRangePreset.ALL -> null to null
            DateRangePreset.CUSTOM -> range.customStartIso to range.customEndIso
            else -> {
                val days = range.preset.days ?: 30
                today.minusDays(days - 1).toIso() to today.toIso()
            }
        }
        AnalyticsEngine.analyze(
            data = data,
            rangeStartIso = startIso,
            rangeEndIso = endIso,
            poorBowelThreshold = prefs.poorBowelThreshold,
            episodeMinDays = prefs.episodeMinDays,
            episodeWindowDays = prefs.episodeWindowDays
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AnalyticsEngine.analyze(AllHealthData())
    )

    val hypothesisResult: StateFlow<HypothesisAnalysisResult> = combine(
        allData,
        hypothesisQuery,
        preferences
    ) { data, query, prefs ->
        AnalyticsEngine.testHypothesis(
            data = data,
            exposure = query.exposure,
            outcome = query.outcome,
            lagDays = query.lagDays,
            poorBowelThreshold = prefs.poorBowelThreshold
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AnalyticsEngine.testHypothesis(AllHealthData(), HypothesisExposure.POOR_BOWEL, HypothesisOutcome.ULCER_SEVERITY, 2)
    )

    fun setSelectedDate(dateIso: String) {
        _selectedDateIso.value = dateIso
    }

    fun selectRangePreset(preset: DateRangePreset) {
        _rangeSelection.value = _rangeSelection.value.copy(preset = preset)
    }

    fun setCustomRange(startIso: String, endIso: String) {
        _rangeSelection.value = RangeSelection(DateRangePreset.CUSTOM, startIso, endIso)
    }

    fun updateHypothesis(
        exposure: HypothesisExposure = _hypothesisQuery.value.exposure,
        outcome: HypothesisOutcome = _hypothesisQuery.value.outcome,
        lagDays: Int = _hypothesisQuery.value.lagDays
    ) {
        _hypothesisQuery.value = HypothesisQuery(exposure, outcome, lagDays)
    }

    // Bowel logging
    fun quickLogBowel(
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
    ) {
        viewModelScope.launch {
            repo.logBowelPreset(
                dateIso = dateIso,
                timeSlot = timeSlot,
                preset = preset,
                quantity = quantity,
                bristolType = bristolType,
                satisfaction = satisfaction,
                straining = straining,
                incompleteEvacuation = incompleteEvacuation,
                bloating = bloating,
                abdominalDiscomfort = abdominalDiscomfort,
                painDuringDefecation = painDuringDefecation,
                notes = notes
            )
            emit("Saved: ${preset.shortLabel} (${timeSlot.lowercase().replaceFirstChar { it.uppercase() }})")
        }
    }

    fun updateBowelEntry(entry: BowelEntry) {
        viewModelScope.launch {
            repo.updateBowelEntry(entry)
            emit("Bowel entry updated")
        }
    }

    fun deleteBowelEntry(entry: BowelEntry) {
        viewModelScope.launch {
            repo.deleteBowelEntry(entry)
            emit("Bowel entry deleted")
        }
    }

    // Daily ulcer status
    fun saveDailyUlcerLog(log: DailyUlcerLog) {
        viewModelScope.launch {
            repo.saveDailyUlcerLog(log)
            val msg = if (log.activeUlcerCount == 0) "Saved: No oral ulcers on ${log.dateIso}"
            else "Ulcer status saved (${log.overallSeverity.lowercase().replaceFirstChar { it.uppercase() }})"
            emit(msg)
        }
    }

    fun deleteDailyUlcerLog(dateIso: String) {
        viewModelScope.launch {
            repo.deleteDailyUlcerLog(dateIso)
            emit("Daily ulcer record removed")
        }
    }

    // Individual ulcers
    fun addNewUlcer(
        location: String,
        appearedDateIso: String,
        diameterMm: Double?,
        initialPain: Int,
        initialSeverity: String,
        description: String?,
        photoUri: Uri?
    ) {
        viewModelScope.launch {
            val savedPath = photoUri?.let { PhotoStorage.copyFromUri(app, it) }
            repo.addNewUlcer(
                location = location,
                appearedDateIso = appearedDateIso,
                diameterMm = diameterMm,
                initialPain = initialPain,
                initialSeverity = initialSeverity,
                description = description,
                photoPath = savedPath
            )
            emit("New individual ulcer registered")
        }
    }

    fun logUlcerFollowUp(
        ulcerId: Long,
        dateIso: String,
        status: UlcerFollowUpStatus,
        pain: Int? = null,
        diameterMm: Double? = null,
        notes: String? = null
    ) {
        viewModelScope.launch {
            repo.logUlcerFollowUp(ulcerId, dateIso, status, pain, diameterMm, notes)
            val label = if (status == UlcerFollowUpStatus.HEALED) "Marked healed ($dateIso)" else "Follow-up saved: ${status.label}"
            emit(label)
        }
    }

    fun updateUlcer(ulcer: UlcerEntity) {
        viewModelScope.launch {
            repo.updateUlcer(ulcer)
            emit("${ulcer.code} updated")
        }
    }

    fun reopenUlcer(ulcerId: Long) {
        viewModelScope.launch {
            repo.reopenUlcer(ulcerId)
            emit("Ulcer reopened as active")
        }
    }

    fun deleteUlcer(ulcer: UlcerEntity) {
        viewModelScope.launch {
            repo.deleteUlcer(ulcer)
            emit("${ulcer.code} deleted")
        }
    }

    fun deleteFollowUp(followUp: UlcerFollowUp) {
        viewModelScope.launch {
            repo.deleteFollowUp(followUp)
            emit("Follow-up deleted")
        }
    }

    fun addPhotoToUlcer(ulcerId: Long, dateIso: String, uri: Uri, caption: String?) {
        viewModelScope.launch {
            val saved = PhotoStorage.copyFromUri(app, uri)
            if (saved != null) {
                repo.addUlcerPhoto(ulcerId, dateIso, saved, caption)
                emit("Photo added locally")
            } else {
                emit("Could not copy selected image")
            }
        }
    }

    fun deletePhoto(photo: UlcerPhoto) {
        viewModelScope.launch {
            repo.deleteUlcerPhoto(photo)
            PhotoStorage.deleteFile(photo.localFilePath)
            emit("Photo deleted")
        }
    }

    // Context & Evening Check-In
    fun saveDailyContext(context: DailyContext) {
        viewModelScope.launch {
            repo.saveDailyContext(context)
            emit("Daily context saved")
        }
    }

    fun saveEveningCheckIn(
        dateIso: String,
        bowelStatus: String,
        ulcerStatus: String,
        unusualEvent: String,
        notes: String?
    ) {
        viewModelScope.launch {
            repo.saveEveningCheckIn(dateIso, bowelStatus, ulcerStatus, unusualEvent, notes)
            emit("Evening check-in saved (existing details preserved)")
        }
    }

    // Medications & Supplements
    fun saveMedication(record: MedicationRecord) {
        viewModelScope.launch {
            repo.saveMedication(record)
            emit("${record.name} saved")
        }
    }

    fun deleteMedication(record: MedicationRecord) {
        viewModelScope.launch {
            repo.deleteMedication(record)
            emit("${record.name} removed")
        }
    }

    // Preferences & Reminders
    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun updateAnalysisCriteria(poorThreshold: Int, minDays: Int, windowDays: Int) {
        viewModelScope.launch {
            prefsRepo.updateAnalysisCriteria(poorThreshold, minDays, windowDays)
            emit("Analysis criteria updated")
        }
    }

    fun toggleReminder(slot: String, enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            prefsRepo.updateReminder(slot, enabled, hour, minute)
            if (enabled) ReminderScheduler.scheduleDaily(app, slot, hour, minute)
            else ReminderScheduler.cancel(app, slot)
            emit(if (enabled) "Reminder enabled" else "Reminder disabled")
        }
    }

    fun dismissDisclaimer() {
        viewModelScope.launch { prefsRepo.dismissDisclaimer() }
    }

    // Export & Backup
    fun exportCsv() {
        viewModelScope.launch {
            val snap = repo.getSnapshot()
            CsvExportManager.exportAllAndShare(app, snap)
                .onSuccess { _shareIntentEvent.emit(it) }
                .onFailure { emit("CSV export failed: ${it.message}") }
        }
    }

    fun exportPdf() {
        viewModelScope.launch {
            val snap = repo.getSnapshot()
            val prefs = preferences.value
            val fullReport = AnalyticsEngine.analyze(
                data = snap,
                poorBowelThreshold = prefs.poorBowelThreshold,
                episodeMinDays = prefs.episodeMinDays,
                episodeWindowDays = prefs.episodeWindowDays
            )
            PdfReportGenerator.generateAndCreateShareIntent(app, snap, fullReport)
                .onSuccess { _shareIntentEvent.emit(it) }
                .onFailure { emit("PDF export failed: ${it.message}") }
        }
    }

    fun writeBackup(uri: Uri) {
        viewModelScope.launch {
            val snap = repo.getSnapshot()
            BackupManager.writeToUri(app, uri, snap)
                .onSuccess { emit("Backup saved successfully") }
                .onFailure { emit("Backup failed: ${it.message}") }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            BackupManager.readFromUri(app, uri)
                .onSuccess {
                    repo.replaceAllData(it)
                    emit("Restored ${it.bowelEntries.size} BM entries & ${it.ulcers.size} ulcers")
                }
                .onFailure { emit("Restore failed: invalid backup file") }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repo.clearAllData()
            emit("All local tracking data cleared")
        }
    }

    private fun emit(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }
}
