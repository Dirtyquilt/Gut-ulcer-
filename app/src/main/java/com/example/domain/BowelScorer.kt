package com.example.domain

import com.example.data.local.BowelEntry
import com.example.data.model.BowelPreset
import com.example.data.model.EveningBowelStatus
import kotlin.math.roundToInt

/**
 * Transparent, non-diagnostic daily bowel function summary and scoring engine (0–100).
 *
 * Design principles:
 * - Missing entries stay null (never treated as zero or normal).
 * - Explicit "No bowel movement" records score 20 (low output marker, not a constipation diagnosis).
 * - Multiple bowel movements are averaged by quality so MORE BMs never inflate the score.
 */
data class DailyBowelSummary(
    val dateIso: String,
    val hasExplicitData: Boolean,
    val isFromEveningFallback: Boolean,
    val totalBms: Int,
    val noBmRecorded: Boolean,
    val satisfactoryCount: Int,
    val unsatisfactoryCount: Int,
    val hardStoolCount: Int,
    val softOrLooseCount: Int,
    val strainingCount: Int,
    val incompleteEvacuationCount: Int,
    val painDuringDefecationCount: Int,
    val avgBristol: Double?,
    val avgBloating: Double?,
    val avgAbdominalDiscomfort: Double?,
    val healthScore: Int?, // 0..100, null when missing
    val lastTimestampMillis: Long?
)

object BowelScorer {

    /**
     * Scores a single actual bowel movement entry (0..100).
     * Weights:
     *  - Consistency / Bristol form: 35 pts
     *  - Satisfaction: 35 pts
     *  - Straining: 15 pts (neutral 10 pts if left unspecified so we don't assume straining)
     *  - Incomplete evacuation: 15 pts (neutral 10 pts if unspecified)
     *  - Penalties: pain during defecation (-8), severe bloating/discomfort >= 7 (-4 each),
     *               very little quantity (-6)
     */
    fun scoreSingleEntry(entry: BowelEntry): Double {
        if (entry.isNoBm) return 20.0

        val preset = BowelPreset.fromKey(entry.preset)
        val bristol = entry.bristolType ?: preset.defaultBristol
        val consistencyPts = when (bristol) {
            3, 4 -> 35.0
            2, 5 -> 24.0
            6 -> 16.0
            1, 7 -> 8.0
            else -> 22.0
        }

        val sat = entry.satisfaction ?: preset.defaultSatisfaction
        val satisfactionPts = when (sat) {
            5 -> 35.0
            4 -> 28.0
            3 -> 20.0
            2 -> 10.0
            1 -> 2.0
            else -> 20.0
        }

        val strainingPts = when (entry.straining) {
            "NONE" -> 15.0
            "MILD" -> 10.0
            "MODERATE" -> 5.0
            "SEVERE" -> 0.0
            else -> 10.0 // Unspecified: neutral, never silently assume straining
        }

        val incompletePts = when (entry.incompleteEvacuation) {
            false -> 15.0
            true -> 3.0
            null -> 10.0
        }

        var penalty = 0.0
        if (entry.painDuringDefecation == true) penalty += 8.0
        if ((entry.bloating ?: 0) >= 7) penalty += 4.0
        if ((entry.abdominalDiscomfort ?: 0) >= 7) penalty += 4.0
        if (entry.quantity == "VERY_LITTLE") penalty += 6.0

        return (consistencyPts + satisfactionPts + strainingPts + incompletePts - penalty)
            .coerceIn(0.0, 100.0)
    }

    fun summarizeDay(
        dateIso: String,
        entries: List<BowelEntry>,
        eveningBowelSummary: String?
    ): DailyBowelSummary {
        if (entries.isEmpty()) {
            val evening = EveningBowelStatus.fromKey(eveningBowelSummary)
            return if (evening != null) {
                DailyBowelSummary(
                    dateIso = dateIso,
                    hasExplicitData = true,
                    isFromEveningFallback = true,
                    totalBms = if (evening == EveningBowelStatus.NO_BM) 0 else 0,
                    noBmRecorded = evening == EveningBowelStatus.NO_BM,
                    satisfactoryCount = 0,
                    unsatisfactoryCount = 0,
                    hardStoolCount = 0,
                    softOrLooseCount = 0,
                    strainingCount = 0,
                    incompleteEvacuationCount = 0,
                    painDuringDefecationCount = 0,
                    avgBristol = null,
                    avgBloating = null,
                    avgAbdominalDiscomfort = null,
                    healthScore = evening.fallbackScore,
                    lastTimestampMillis = null
                )
            } else {
                DailyBowelSummary(
                    dateIso = dateIso,
                    hasExplicitData = false,
                    isFromEveningFallback = false,
                    totalBms = 0,
                    noBmRecorded = false,
                    satisfactoryCount = 0,
                    unsatisfactoryCount = 0,
                    hardStoolCount = 0,
                    softOrLooseCount = 0,
                    strainingCount = 0,
                    incompleteEvacuationCount = 0,
                    painDuringDefecationCount = 0,
                    avgBristol = null,
                    avgBloating = null,
                    avgAbdominalDiscomfort = null,
                    healthScore = null,
                    lastTimestampMillis = null
                )
            }
        }

        val actualBms = entries.filter { !it.isNoBm }
        val explicitNoBm = entries.any { it.isNoBm } && actualBms.isEmpty()

        if (explicitNoBm) {
            return DailyBowelSummary(
                dateIso = dateIso,
                hasExplicitData = true,
                isFromEveningFallback = entries.all { it.fromEveningCheckIn },
                totalBms = 0,
                noBmRecorded = true,
                satisfactoryCount = 0,
                unsatisfactoryCount = 0,
                hardStoolCount = 0,
                softOrLooseCount = 0,
                strainingCount = 0,
                incompleteEvacuationCount = 0,
                painDuringDefecationCount = 0,
                avgBristol = null,
                avgBloating = entries.mapNotNull { it.bloating }.takeIf { it.isNotEmpty() }?.average(),
                avgAbdominalDiscomfort = entries.mapNotNull { it.abdominalDiscomfort }.takeIf { it.isNotEmpty() }?.average(),
                healthScore = 20,
                lastTimestampMillis = entries.maxOfOrNull { it.timestampMillis }
            )
        }

        val scores = actualBms.map { scoreSingleEntry(it) }
        val avgScore = scores.average().roundToInt().coerceIn(0, 100)

        val satisfactory = actualBms.count { (it.satisfaction ?: BowelPreset.fromKey(it.preset).defaultSatisfaction ?: 3) >= 4 }
        val unsatisfactory = actualBms.count { (it.satisfaction ?: BowelPreset.fromKey(it.preset).defaultSatisfaction ?: 3) <= 2 }
        val hard = actualBms.count {
            val b = it.bristolType ?: BowelPreset.fromKey(it.preset).defaultBristol
            b == 1 || b == 2 || it.preset == BowelPreset.HARD_DIFFICULT.key
        }
        val softLoose = actualBms.count {
            val b = it.bristolType ?: BowelPreset.fromKey(it.preset).defaultBristol
            b == 6 || b == 7 || it.preset == BowelPreset.SOFT_LOOSE.key
        }
        val straining = actualBms.count { it.straining != null && it.straining != "NONE" }
        val incomplete = actualBms.count { it.incompleteEvacuation == true }
        val painDef = actualBms.count { it.painDuringDefecation == true }

        val bristolValues = actualBms.mapNotNull { it.bristolType ?: BowelPreset.fromKey(it.preset).defaultBristol }
        val bloatingValues = entries.mapNotNull { it.bloating }
        val discomfortValues = entries.mapNotNull { it.abdominalDiscomfort }

        return DailyBowelSummary(
            dateIso = dateIso,
            hasExplicitData = true,
            isFromEveningFallback = false,
            totalBms = actualBms.size,
            noBmRecorded = false,
            satisfactoryCount = satisfactory,
            unsatisfactoryCount = unsatisfactory,
            hardStoolCount = hard,
            softOrLooseCount = softLoose,
            strainingCount = straining,
            incompleteEvacuationCount = incomplete,
            painDuringDefecationCount = painDef,
            avgBristol = bristolValues.takeIf { it.isNotEmpty() }?.average(),
            avgBloating = bloatingValues.takeIf { it.isNotEmpty() }?.average(),
            avgAbdominalDiscomfort = discomfortValues.takeIf { it.isNotEmpty() }?.average(),
            healthScore = avgScore,
            lastTimestampMillis = actualBms.maxOfOrNull { it.timestampMillis }
        )
    }

    const val SCORING_EXPLANATION =
        "Each bowel movement is scored 0–100 from Bristol stool consistency (35 pts: types 3–4 highest), " +
            "satisfaction (35 pts), straining (15 pts; neutral if unspecified), and incomplete evacuation " +
            "(15 pts; neutral if unspecified), minus small penalties for pain during defecation (-8), severe " +
            "bloating/discomfort (-4 each), or very little quantity (-6). Multiple entries are averaged so " +
            "frequency alone never inflates the score. Explicit no-BM days score 20; unlogged days remain missing. " +
            "This score is a personal trend index and does not diagnose constipation."
}
