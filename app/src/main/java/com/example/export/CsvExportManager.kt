package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.repository.AllHealthData
import com.example.domain.AnalyticsEngine
import com.example.util.AppDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Generates all 5 required CSV datasets in cache/exports/ and shares them via FileProvider.
 */
object CsvExportManager {

    private fun csv(value: Any?): String {
        val raw = value?.toString() ?: ""
        return if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else raw
    }

    fun buildIndividualBowelCsv(data: AllHealthData): String = buildString {
        appendLine("id,date,time,time_slot,preset,is_no_bm,quantity,bristol_type,satisfaction_1_5,straining,incomplete_evacuation,bloating_0_10,abdominal_discomfort_0_10,pain_during_defecation,from_evening_checkin,notes")
        data.bowelEntries.sortedBy { "${it.dateIso}_${it.timestampMillis}" }.forEach { b ->
            appendLine(
                listOf(
                    b.id, b.dateIso, AppDate.formatTime(b.timestampMillis), b.timeSlot, b.preset,
                    b.isNoBm, b.quantity, b.bristolType, b.satisfaction, b.straining,
                    b.incompleteEvacuation, b.bloating, b.abdominalDiscomfort, b.painDuringDefecation,
                    b.fromEveningCheckIn, b.notes
                ).joinToString(",") { csv(it) }
            )
        }
    }

    fun buildDailyBowelSummaryCsv(data: AllHealthData): String = buildString {
        appendLine("date,has_explicit_data,health_score_0_100,total_bms,no_bm_recorded,satisfactory_count,unsatisfactory_count,hard_stool_count,soft_or_loose_count,straining_count,incomplete_evacuation_count,avg_bristol,avg_bloating,avg_abdominal_discomfort,rolling_7d_score,rolling_30d_score")
        AnalyticsEngine.buildDailySeries(data).forEach { s ->
            val b = s.bowelSummary
            appendLine(
                listOf(
                    s.dateIso, b.hasExplicitData, b.healthScore, b.totalBms, b.noBmRecorded,
                    b.satisfactoryCount, b.unsatisfactoryCount, b.hardStoolCount, b.softOrLooseCount,
                    b.strainingCount, b.incompleteEvacuationCount,
                    b.avgBristol?.fmt2(), b.avgBloating?.fmt2(), b.avgAbdominalDiscomfort?.fmt2(),
                    s.rolling7Bowel?.fmt2(), s.rolling30Bowel?.fmt2()
                ).joinToString(",") { csv(it) }
            )
        }
    }

    fun buildIndividualUlcersCsv(data: AllHealthData): String = buildString {
        appendLine("id,code,location,appeared_date,healed_date,duration_days,is_active,initial_diameter_mm,current_diameter_mm,initial_pain_0_10,current_pain_0_10,initial_severity,follow_up_count,photo_count,description")
        val followByUlcer = data.followUps.groupBy { it.ulcerId }
        val photosByUlcer = data.photos.groupBy { it.ulcerId }
        data.ulcers.sortedBy { it.appearedDateIso }.forEach { u ->
            val endDate = u.healedDateIso ?: AppDate.today().toIso()
            val duration = maxOf(1, AppDate.daysBetweenIso(u.appearedDateIso, endDate))
            appendLine(
                listOf(
                    u.id, u.code, u.location, u.appearedDateIso, u.healedDateIso,
                    duration, u.isActive, u.initialDiameterMm, u.currentDiameterMm,
                    u.initialPain, u.currentPain, u.initialSeverity,
                    followByUlcer[u.id]?.size ?: 0, photosByUlcer[u.id]?.size ?: 0, u.description
                ).joinToString(",") { csv(it) }
            )
        }
    }

    fun buildDailyUlcerSummaryCsv(data: AllHealthData): String = buildString {
        appendLine("date,has_explicit_log,active_ulcer_count,overall_pain_0_10,overall_severity,change_from_yesterday,eating_difficulty,speaking_difficulty,new_ulcers_appeared_count,ulcers_healed_count,rolling_7d_severity,rolling_30d_severity,from_evening_checkin,notes")
        AnalyticsEngine.buildDailySeries(data).forEach { s ->
            val l = s.ulcerLog
            appendLine(
                listOf(
                    s.dateIso, l != null, l?.activeUlcerCount, l?.overallPain,
                    l?.overallSeverity, l?.changeFromYesterday, l?.eatingDifficulty,
                    l?.speakingDifficulty, s.newUlcerCount, s.healedUlcerCount,
                    s.rolling7UlcerSeverity?.fmt2(), s.rolling30UlcerSeverity?.fmt2(),
                    l?.fromEveningCheckIn, l?.notes
                ).joinToString(",") { csv(it) }
            )
        }
    }

    fun buildContextualVariablesCsv(data: AllHealthData): String = buildString {
        appendLine("date,water_litres,dietary_fibre,fruits_and_veg,spicy_or_acidic_food,outside_food,sleep_hours,sleep_quality_0_10,stress_0_10,physical_activity,fever_or_illness,active_med_count,medication_change_day,evening_bowel,evening_ulcer,evening_unusual_event,notes")
        AnalyticsEngine.buildDailySeries(data).forEach { s ->
            val c = s.context
            if (c != null || s.hasMedicationChangeOnDay || s.activeMedCount > 0) {
                appendLine(
                    listOf(
                        s.dateIso, c?.waterLitres, c?.dietaryFibre, c?.fruitsAndVeg,
                        c?.spicyOrAcidicFood, c?.outsideFood, c?.sleepHours, c?.sleepQuality,
                        c?.stress, c?.physicalActivity, c?.feverOrIllness,
                        s.activeMedCount, s.hasMedicationChangeOnDay,
                        c?.eveningBowelSummary, c?.eveningUlcerSummary, c?.eveningUnusualEvent, c?.notes
                    ).joinToString(",") { csv(it) }
                )
            }
        }
    }

    suspend fun exportAllAndShare(context: Context, data: AllHealthData): Result<Intent> =
        withContext(Dispatchers.IO) {
            runCatching {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val files = listOf(
                    "individual_bowel_movements.csv" to buildIndividualBowelCsv(data),
                    "daily_bowel_summaries.csv" to buildDailyBowelSummaryCsv(data),
                    "individual_ulcers.csv" to buildIndividualUlcersCsv(data),
                    "daily_ulcer_summaries.csv" to buildDailyUlcerSummaryCsv(data),
                    "contextual_variables.csv" to buildContextualVariablesCsv(data)
                ).map { (name, content) ->
                    val f = File(exportDir, name)
                    f.writeText(content, Charsets.UTF_8)
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                }

                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "text/csv"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(files))
                    putExtra(Intent.EXTRA_SUBJECT, "Gut & Ulcer Tracker CSV Export")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }

    private fun Double.fmt2(): String = String.format(java.util.Locale.US, "%.2f", this)
}
