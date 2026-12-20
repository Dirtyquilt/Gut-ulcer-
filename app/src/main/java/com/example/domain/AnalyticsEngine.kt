package com.example.domain

import com.example.data.local.DailyContext
import com.example.data.local.DailyUlcerLog
import com.example.data.local.MedicationRecord
import com.example.data.local.UlcerEntity
import com.example.data.model.LevelThree
import com.example.data.model.SeverityLevel
import com.example.data.model.UlcerChange
import com.example.data.repository.AllHealthData
import com.example.util.AppDate
import kotlin.math.abs

enum class DateRangePreset(val label: String, val days: Int?) {
    DAYS_7("7d", 7),
    DAYS_14("14d", 14),
    DAYS_30("30d", 30),
    DAYS_90("90d", 90),
    MONTHS_6("6m", 180),
    ALL("All", null),
    CUSTOM("Custom", null)
}

enum class HypothesisExposure(val key: String, val label: String) {
    POOR_BOWEL("POOR_BOWEL", "Poor bowel function"),
    CONSTIPATION_EPISODE("CONSTIPATION_EPISODE", "Consecutive poor-bowel episode"),
    HARD_STOOLS("HARD_STOOLS", "Hard stools (Bristol 1–2)"),
    INCOMPLETE_EVACUATION("INCOMPLETE_EVACUATION", "Incomplete evacuation"),
    LOW_BM_FREQUENCY("LOW_BM_FREQUENCY", "No / reduced bowel movement")
}

enum class HypothesisOutcome(val key: String, val label: String) {
    NEW_ULCERS("NEW_ULCERS", "New ulcer formation"),
    ULCER_SEVERITY("ULCER_SEVERITY", "Overall ulcer severity"),
    ULCER_PAIN("ULCER_PAIN", "Ulcer pain"),
    ULCER_COUNT("ULCER_COUNT", "Active ulcer count"),
    HEALING_DURATION("HEALING_DURATION", "Healing duration (days)")
}

data class DailyRecordSnapshot(
    val dateIso: String,
    val bowelSummary: DailyBowelSummary,
    val ulcerLog: DailyUlcerLog?,
    val ulcerSeverityNumeric: Double?, // 0..3 or null if missing
    val ulcerPainNumeric: Double?, // 0..10 or null if missing
    val activeUlcerCountNumeric: Double?, // 0..4+ or null if missing
    val newUlcerCount: Int, // count of individual ulcers whose appearedDateIso == dateIso
    val healedUlcerCount: Int, // count of individual ulcers healed on this date
    val context: DailyContext?,
    val hasMedicationChangeOnDay: Boolean,
    val activeMedCount: Int,
    val rolling7Bowel: Double? = null,
    val rolling7UlcerSeverity: Double? = null,
    val rolling30Bowel: Double? = null,
    val rolling30UlcerSeverity: Double? = null
)

data class LagResult(
    val lagDays: Int,
    val correlation: CorrelationResult
)

data class PoorBowelEpisode(
    val startDateIso: String,
    val endDateIso: String,
    val durationDays: Int,
    val avgScore: Double,
    val totalBms: Int,
    val hardStoolCount: Int,
    val looseStoolCount: Int,
    val noBmDays: Int,
    val strainingEvents: Int,
    val incompleteEvents: Int,
    val newUlcersDuring: Int,
    val newUlcersAfterWindow: Int,
    val worsenedDuringOrAfter: Boolean,
    val daysToFirstNewUlcer: Int?,
    val improvedAfterRecovery: Boolean?
)

data class GroupComparisonStats(
    val groupLabel: String,
    val dayCount: Int,
    val avgUlcerSeverity: Double?,
    val avgUlcerPain: Double?,
    val avgActiveUlcerCount: Double?,
    val newUlcerRatePercent: Double?,
    val ulcerFreeRatePercent: Double?
)

data class UlcerStatsSummary(
    val totalTrackedUlcers: Int,
    val activeUlcersCount: Int,
    val healedUlcersCount: Int,
    val averageHealingDays: Double?,
    val maxSimultaneousUlcers: Int,
    val ulcerFreeDaysRecorded: Int,
    val totalDaysWithUlcerData: Int,
    val recurrencesPer30TrackedDays: Double?
)

data class ConfounderCorrelation(
    val variableName: String,
    val nBowel: Int,
    val rWithBowel: Double?,
    val nUlcer: Int,
    val rWithUlcerSeverity: Double?
)

data class HypothesisAnalysisResult(
    val exposure: HypothesisExposure,
    val outcome: HypothesisOutcome,
    val lagDays: Int,
    val n: Int,
    val correlation: CorrelationResult?,
    val exposedGroupAvg: Double?,
    val unexposedGroupAvg: Double?,
    val exposedCount: Int,
    val unexposedCount: Int,
    val plainLanguageSummary: String,
    val chartPoints: List<Pair<String, Pair<Double, Double>>> // label -> (x, y)
)

data class InsightItem(
    val id: String,
    val title: String,
    val detail: String,
    val observationWindow: String,
    val tone: InsightTone
)

enum class InsightTone { NEUTRAL, POSITIVE, CAUTION, INFO }

data class FullAnalyticsReport(
    val rangeStartIso: String?,
    val rangeEndIso: String?,
    val totalCalendarDaysInRange: Int,
    val recordedBowelDays: Int,
    val recordedUlcerDays: Int,
    val pairedDays: Int,
    val timeline: List<DailyRecordSnapshot>,
    val bowelVsSeverity: CorrelationResult,
    val bowelVsCount: CorrelationResult,
    val bowelVsPain: CorrelationResult,
    val bowelVsNewUlcer: CorrelationResult,
    val lagResults: List<LagResult>,
    val strongestLag: LagResult?,
    val episodes: List<PoorBowelEpisode>,
    val episodeWindowDays: Int,
    val normalGroup: GroupComparisonStats,
    val poorGroup: GroupComparisonStats,
    val ulcerStats: UlcerStatsSummary,
    val confounders: List<ConfounderCorrelation>,
    val regression: MultivariableRegressionResult,
    val insights: List<InsightItem>,
    val currentConsecutivePoorDays: Int,
    val currentUlcerEpisodeDays: Int
)

object AnalyticsEngine {
    val STANDARD_LAGS = listOf(0, 1, 2, 3, 4, 5, 7)

    fun buildDailySeries(
        data: AllHealthData,
        rangeStartIso: String? = null,
        rangeEndIso: String? = null
    ): List<DailyRecordSnapshot> {
        val bowelByDate = data.bowelEntries.groupBy { it.dateIso }
        val ulcerLogByDate = data.dailyUlcerLogs.associateBy { it.dateIso }
        val contextByDate = data.contexts.associateBy { it.dateIso }
        val newUlcersByDate = data.ulcers.groupBy { it.appearedDateIso }
        val healedUlcersByDate = data.ulcers.filter { it.healedDateIso != null }.groupBy { it.healedDateIso!! }

        val allRecordedDates = buildSet {
            addAll(bowelByDate.keys)
            addAll(ulcerLogByDate.keys)
            addAll(contextByDate.keys)
            addAll(newUlcersByDate.keys)
            addAll(healedUlcersByDate.keys)
        }.mapNotNull { AppDate.parseOrNull(it) }

        if (allRecordedDates.isEmpty() && rangeStartIso == null) return emptyList()

        val start = AppDate.parseOrNull(rangeStartIso) ?: allRecordedDates.minOrNull() ?: AppDate.today()
        val end = AppDate.parseOrNull(rangeEndIso) ?: maxOf(allRecordedDates.maxOrNull() ?: AppDate.today(), AppDate.today())
        val dates = AppDate.rangeInclusive(start, end)

        val baseList = dates.map { d ->
            val iso = d.toIso()
            val ctx = contextByDate[iso]
            val bSummary = BowelScorer.summarizeDay(iso, bowelByDate[iso].orEmpty(), ctx?.eveningBowelSummary)
            val uLog = ulcerLogByDate[iso]
            val sevNumeric = uLog?.let { SeverityLevel.fromKey(it.overallSeverity).numericScore.toDouble() }
            val painNumeric = uLog?.overallPain?.toDouble()
            val countNumeric = uLog?.activeUlcerCount?.toDouble()

            val medChange = data.medications.any { it.startDateIso == iso || it.endDateIso == iso }
            val activeMeds = data.medications.count { m ->
                m.startDateIso <= iso && (m.endDateIso == null || m.endDateIso >= iso)
            }

            DailyRecordSnapshot(
                dateIso = iso,
                bowelSummary = bSummary,
                ulcerLog = uLog,
                ulcerSeverityNumeric = sevNumeric,
                ulcerPainNumeric = painNumeric,
                activeUlcerCountNumeric = countNumeric,
                newUlcerCount = newUlcersByDate[iso]?.size ?: 0,
                healedUlcerCount = healedUlcersByDate[iso]?.size ?: 0,
                context = ctx,
                hasMedicationChangeOnDay = medChange,
                activeMedCount = activeMeds
            )
        }

        // Compute 7-day and 30-day rolling averages over non-missing values
        return baseList.mapIndexed { idx, snap ->
            val win7 = baseList.subList(maxOf(0, idx - 6), idx + 1)
            val win30 = baseList.subList(maxOf(0, idx - 29), idx + 1)
            val r7Bowel = win7.mapNotNull { it.bowelSummary.healthScore?.toDouble() }.takeIf { it.isNotEmpty() }?.average()
            val r7Ulcer = win7.mapNotNull { it.ulcerSeverityNumeric }.takeIf { it.isNotEmpty() }?.average()
            val r30Bowel = win30.mapNotNull { it.bowelSummary.healthScore?.toDouble() }.takeIf { it.isNotEmpty() }?.average()
            val r30Ulcer = win30.mapNotNull { it.ulcerSeverityNumeric }.takeIf { it.isNotEmpty() }?.average()
            snap.copy(
                rolling7Bowel = r7Bowel,
                rolling7UlcerSeverity = r7Ulcer,
                rolling30Bowel = r30Bowel,
                rolling30UlcerSeverity = r30Ulcer
            )
        }
    }

    fun analyze(
        data: AllHealthData,
        rangeStartIso: String? = null,
        rangeEndIso: String? = null,
        poorBowelThreshold: Int = 50,
        episodeMinDays: Int = 2,
        episodeWindowDays: Int = 3
    ): FullAnalyticsReport {
        // Build complete series first so rolling averages & lag lookups remain accurate
        val fullSeries = buildDailySeries(data)
        val filtered = fullSeries.filter { snap ->
            (rangeStartIso == null || snap.dateIso >= rangeStartIso) &&
                (rangeEndIso == null || snap.dateIso <= rangeEndIso)
        }

        val recordedBowel = filtered.count { it.bowelSummary.healthScore != null }
        val recordedUlcer = filtered.count { it.ulcerSeverityNumeric != null }
        val paired = filtered.count { it.bowelSummary.healthScore != null && it.ulcerSeverityNumeric != null }

        val bowelVsSeverity = StatisticsMath.computeCorrelation(
            "Bowel health score",
            "Ulcer severity",
            filtered.mapNotNull { s ->
                val b = s.bowelSummary.healthScore?.toDouble() ?: return@mapNotNull null
                val u = s.ulcerSeverityNumeric ?: return@mapNotNull null
                b to u
            }
        )
        val bowelVsCount = StatisticsMath.computeCorrelation(
            "Bowel health score",
            "Active ulcer count",
            filtered.mapNotNull { s ->
                val b = s.bowelSummary.healthScore?.toDouble() ?: return@mapNotNull null
                val u = s.activeUlcerCountNumeric ?: return@mapNotNull null
                b to u
            }
        )
        val bowelVsPain = StatisticsMath.computeCorrelation(
            "Bowel health score",
            "Ulcer pain",
            filtered.mapNotNull { s ->
                val b = s.bowelSummary.healthScore?.toDouble() ?: return@mapNotNull null
                val u = s.ulcerPainNumeric ?: return@mapNotNull null
                b to u
            }
        )
        val bowelVsNewUlcer = StatisticsMath.computeCorrelation(
            "Bowel health score",
            "New ulcer formed",
            filtered.mapNotNull { s ->
                val b = s.bowelSummary.healthScore?.toDouble() ?: return@mapNotNull null
                val hasUlcerInfo = s.ulcerLog != null || s.newUlcerCount > 0
                if (!hasUlcerInfo) return@mapNotNull null
                val isNew = if (s.newUlcerCount > 0 || s.ulcerLog?.changeFromYesterday == UlcerChange.NEW_ULCERS.key) 1.0 else 0.0
                b to isNew
            }
        )

        // Lag analysis (0, 1, 2, 3, 4, 5, 7 days) using fullSeries index for valid t+k inside selected range
        val byDateIdx = fullSeries.withIndex().associate { it.value.dateIso to it.index }
        val lagResults = STANDARD_LAGS.map { lag ->
            val pairs = filtered.mapNotNull { s ->
                val b = s.bowelSummary.healthScore?.toDouble() ?: return@mapNotNull null
                val idx = byDateIdx[s.dateIso] ?: return@mapNotNull null
                val futureIdx = idx + lag
                if (futureIdx !in fullSeries.indices) return@mapNotNull null
                val u = fullSeries[futureIdx].ulcerSeverityNumeric ?: return@mapNotNull null
                b to u
            }
            LagResult(
                lagDays = lag,
                correlation = StatisticsMath.computeCorrelation("Bowel score (t)", "Ulcer severity (t+${lag}d)", pairs)
            )
        }
        val strongestLag = lagResults
            .filter { it.correlation.n >= 5 && (it.correlation.spearmanRho ?: it.correlation.pearsonR) != null }
            .maxByOrNull { abs(it.correlation.spearmanRho ?: it.correlation.pearsonR ?: 0.0) }

        // Episodes detection
        val episodes = detectPoorBowelEpisodes(filtered, fullSeries, poorBowelThreshold, episodeMinDays, episodeWindowDays)

        // Normal (>= 70) vs Poor (< poorBowelThreshold) comparison
        val normalDays = filtered.filter { (it.bowelSummary.healthScore ?: -1) >= 70 && it.ulcerSeverityNumeric != null }
        val poorDays = filtered.filter {
            val score = it.bowelSummary.healthScore
            score != null && score < poorBowelThreshold && it.ulcerSeverityNumeric != null
        }

        val normalGroup = buildGroupStats("Normal (score ≥ 70)", normalDays)
        val poorGroup = buildGroupStats("Poor (score < $poorBowelThreshold)", poorDays)

        // Individual ulcer longitudinal stats
        val ulcerStats = computeUlcerStats(data.ulcers, filtered)

        // Confounding correlations
        val confounders = computeConfounders(filtered)

        // Exploratory multivariable regression (strictly guarded)
        val regression = computeRegression(filtered)

        // Current ongoing streaks (computed from fullSeries up to today)
        val consecutivePoor = computeCurrentConsecutivePoor(fullSeries, poorBowelThreshold)
        val currentUlcerEpisode = computeCurrentUlcerEpisodeDays(data.ulcers, fullSeries)

        val insights = generateInsights(
            filtered = filtered,
            bowelVsSeverity = bowelVsSeverity,
            strongestLag = strongestLag,
            normalGroup = normalGroup,
            poorGroup = poorGroup,
            episodes = episodes,
            consecutivePoor = consecutivePoor
        )

        return FullAnalyticsReport(
            rangeStartIso = filtered.firstOrNull()?.dateIso,
            rangeEndIso = filtered.lastOrNull()?.dateIso,
            totalCalendarDaysInRange = filtered.size,
            recordedBowelDays = recordedBowel,
            recordedUlcerDays = recordedUlcer,
            pairedDays = paired,
            timeline = filtered,
            bowelVsSeverity = bowelVsSeverity,
            bowelVsCount = bowelVsCount,
            bowelVsPain = bowelVsPain,
            bowelVsNewUlcer = bowelVsNewUlcer,
            lagResults = lagResults,
            strongestLag = strongestLag,
            episodes = episodes,
            episodeWindowDays = episodeWindowDays,
            normalGroup = normalGroup,
            poorGroup = poorGroup,
            ulcerStats = ulcerStats,
            confounders = confounders,
            regression = regression,
            insights = insights,
            currentConsecutivePoorDays = consecutivePoor,
            currentUlcerEpisodeDays = currentUlcerEpisode
        )
    }

    private fun buildGroupStats(label: String, days: List<DailyRecordSnapshot>): GroupComparisonStats {
        if (days.isEmpty()) {
            return GroupComparisonStats(label, 0, null, null, null, null, null)
        }
        val avgSev = days.mapNotNull { it.ulcerSeverityNumeric }.takeIf { it.isNotEmpty() }?.average()
        val avgPain = days.mapNotNull { it.ulcerPainNumeric }.takeIf { it.isNotEmpty() }?.average()
        val avgCount = days.mapNotNull { it.activeUlcerCountNumeric }.takeIf { it.isNotEmpty() }?.average()
        val newRate = days.count {
            it.newUlcerCount > 0 || it.ulcerLog?.changeFromYesterday == UlcerChange.NEW_ULCERS.key
        } * 100.0 / days.size
        val freeRate = days.count { (it.activeUlcerCountNumeric ?: -1.0) == 0.0 } * 100.0 / days.size
        return GroupComparisonStats(label, days.size, avgSev, avgPain, avgCount, newRate, freeRate)
    }

    private fun detectPoorBowelEpisodes(
        filtered: List<DailyRecordSnapshot>,
        fullSeries: List<DailyRecordSnapshot>,
        poorThreshold: Int,
        minDays: Int,
        windowDays: Int
    ): List<PoorBowelEpisode> {
        val episodes = mutableListOf<PoorBowelEpisode>()
        val idxByDate = fullSeries.withIndex().associate { it.value.dateIso to it.index }

        var i = 0
        while (i < filtered.size) {
            val score = filtered[i].bowelSummary.healthScore
            if (score != null && score < poorThreshold) {
                var j = i
                while (j + 1 < filtered.size) {
                    val nextScore = filtered[j + 1].bowelSummary.healthScore
                    if (nextScore != null && nextScore < poorThreshold) j++ else break
                }
                val duration = j - i + 1
                if (duration >= minDays) {
                    val slice = filtered.subList(i, j + 1)
                    val endIdx = idxByDate[slice.last().dateIso] ?: -1
                    val postSlice = if (endIdx in fullSeries.indices) {
                        val pStart = (endIdx + 1).coerceAtMost(fullSeries.size)
                        val pEnd = (endIdx + 1 + windowDays).coerceAtMost(fullSeries.size)
                        fullSeries.subList(pStart, pEnd)
                    } else emptyList()

                    val newDuring = slice.sumOf { it.newUlcerCount }
                    val newAfter = postSlice.sumOf { it.newUlcerCount }
                    val worsened = (slice + postSlice).any {
                        it.ulcerLog?.changeFromYesterday == UlcerChange.WORSENED.key ||
                            it.ulcerLog?.changeFromYesterday == UlcerChange.NEW_ULCERS.key
                    }

                    val firstUlcerDay = (slice + postSlice).indexOfFirst {
                        it.newUlcerCount > 0 || it.ulcerLog?.changeFromYesterday == UlcerChange.NEW_ULCERS.key
                    }.takeIf { it >= 0 }

                    val duringMaxSev = slice.mapNotNull { it.ulcerSeverityNumeric }.maxOrNull()
                    val recoveredIdx = if (endIdx in fullSeries.indices) {
                        (endIdx + 1 until minOf(fullSeries.size, endIdx + 10)).firstOrNull { k ->
                            (fullSeries[k].bowelSummary.healthScore ?: -1) >= 70
                        }
                    } else null
                    val improvedAfterRecovery = if (duringMaxSev != null && recoveredIdx != null) {
                        val afterSev = fullSeries.subList(recoveredIdx, minOf(fullSeries.size, recoveredIdx + 4))
                            .mapNotNull { it.ulcerSeverityNumeric }
                            .minOrNull()
                        afterSev?.let { it < duringMaxSev }
                    } else null

                    episodes.add(
                        PoorBowelEpisode(
                            startDateIso = slice.first().dateIso,
                            endDateIso = slice.last().dateIso,
                            durationDays = duration,
                            avgScore = slice.mapNotNull { it.bowelSummary.healthScore?.toDouble() }.average(),
                            totalBms = slice.sumOf { it.bowelSummary.totalBms },
                            hardStoolCount = slice.sumOf { it.bowelSummary.hardStoolCount },
                            looseStoolCount = slice.sumOf { it.bowelSummary.softOrLooseCount },
                            noBmDays = slice.count { it.bowelSummary.noBmRecorded },
                            strainingEvents = slice.sumOf { it.bowelSummary.strainingCount },
                            incompleteEvents = slice.sumOf { it.bowelSummary.incompleteEvacuationCount },
                            newUlcersDuring = newDuring,
                            newUlcersAfterWindow = newAfter,
                            worsenedDuringOrAfter = worsened,
                            daysToFirstNewUlcer = firstUlcerDay,
                            improvedAfterRecovery = improvedAfterRecovery
                        )
                    )
                }
                i = j + 1
            } else {
                i++
            }
        }
        return episodes
    }

    private fun computeUlcerStats(ulcers: List<UlcerEntity>, filtered: List<DailyRecordSnapshot>): UlcerStatsSummary {
        val healed = ulcers.filter { !it.isActive && it.healedDateIso != null }
        val durations = healed.map { u ->
            maxOf(1, AppDate.daysBetweenIso(u.appearedDateIso, u.healedDateIso!!))
        }
        val maxSimultaneous = filtered.maxOfOrNull { snap ->
            ulcers.count { u ->
                u.appearedDateIso <= snap.dateIso && (u.healedDateIso == null || u.healedDateIso >= snap.dateIso)
            }
        } ?: 0

        val daysWithUlcerData = filtered.count { it.ulcerLog != null }
        val ulcerFreeDays = filtered.count { it.ulcerLog?.activeUlcerCount == 0 }

        val firstIso = filtered.firstOrNull()?.dateIso
        val lastIso = filtered.lastOrNull()?.dateIso
        val ulcersInRange = if (firstIso != null && lastIso != null) {
            ulcers.count { it.appearedDateIso in firstIso..lastIso }
        } else 0
        val recurrencePer30 = if (filtered.size >= 7) {
            ulcersInRange * 30.0 / filtered.size.toDouble()
        } else null

        return UlcerStatsSummary(
            totalTrackedUlcers = ulcers.size,
            activeUlcersCount = ulcers.count { it.isActive },
            healedUlcersCount = healed.size,
            averageHealingDays = durations.takeIf { it.isNotEmpty() }?.average(),
            maxSimultaneousUlcers = maxSimultaneous,
            ulcerFreeDaysRecorded = ulcerFreeDays,
            totalDaysWithUlcerData = daysWithUlcerData,
            recurrencesPer30TrackedDays = recurrencePer30
        )
    }

    private fun computeConfounders(filtered: List<DailyRecordSnapshot>): List<ConfounderCorrelation> {
        fun build(name: String, extractor: (DailyRecordSnapshot) -> Double?): ConfounderCorrelation {
            val bowelPairs = filtered.mapNotNull { s ->
                val x = extractor(s) ?: return@mapNotNull null
                val y = s.bowelSummary.healthScore?.toDouble() ?: return@mapNotNull null
                x to y
            }
            val ulcerPairs = filtered.mapNotNull { s ->
                val x = extractor(s) ?: return@mapNotNull null
                val y = s.ulcerSeverityNumeric ?: return@mapNotNull null
                x to y
            }
            return ConfounderCorrelation(
                variableName = name,
                nBowel = bowelPairs.size,
                rWithBowel = StatisticsMath.spearmanRho(bowelPairs.map { it.first }, bowelPairs.map { it.second }),
                nUlcer = ulcerPairs.size,
                rWithUlcerSeverity = StatisticsMath.spearmanRho(ulcerPairs.map { it.first }, ulcerPairs.map { it.second })
            )
        }

        return listOf(
            build("Water intake (L)") { it.context?.waterLitres },
            build("Dietary fibre") { LevelThree.fromKey(it.context?.dietaryFibre)?.numericValue?.toDouble() },
            build("Fruits & vegetables") { LevelThree.fromKey(it.context?.fruitsAndVeg)?.numericValue?.toDouble() },
            build("Spicy / acidic food") { it.context?.spicyOrAcidicFood?.let { b -> if (b) 1.0 else 0.0 } },
            build("Outside food") { it.context?.outsideFood?.let { b -> if (b) 1.0 else 0.0 } },
            build("Sleep duration (h)") { it.context?.sleepHours },
            build("Sleep quality (0–10)") { it.context?.sleepQuality?.toDouble() },
            build("Stress (0–10)") { it.context?.stress?.toDouble() },
            build("Physical activity") { LevelThree.fromKey(it.context?.physicalActivity)?.numericValue?.toDouble() },
            build("Fever or illness") { it.context?.feverOrIllness?.let { b -> if (b) 1.0 else 0.0 } },
            build("Medication change") { if (it.hasMedicationChangeOnDay) 1.0 else 0.0 }
        )
    }

    private fun computeRegression(filtered: List<DailyRecordSnapshot>): MultivariableRegressionResult {
        val candidates = listOf<Pair<String, (DailyRecordSnapshot) -> Double?>>(
            "Bowel health score" to { it.bowelSummary.healthScore?.toDouble() },
            "Water intake (L)" to { it.context?.waterLitres },
            "Sleep hours" to { it.context?.sleepHours },
            "Stress (0–10)" to { it.context?.stress?.toDouble() }
        )
        val rows = mutableListOf<DoubleArray>()
        val targets = mutableListOf<Double>()
        for (s in filtered) {
            val y = s.ulcerSeverityNumeric ?: continue
            val vals = candidates.map { it.second(s) }
            if (vals.all { it != null }) {
                rows.add(DoubleArray(vals.size) { i -> vals[i]!! })
                targets.add(y)
            }
        }
        return StatisticsMath.fitExploratoryOls(candidates.map { it.first }, rows, targets)
    }

    private fun computeCurrentConsecutivePoor(fullSeries: List<DailyRecordSnapshot>, threshold: Int): Int {
        var streak = 0
        for (i in fullSeries.indices.reversed()) {
            val score = fullSeries[i].bowelSummary.healthScore
            if (score == null) {
                if (i == fullSeries.lastIndex) continue // Today not yet logged
                else break
            }
            if (score < threshold) streak++ else break
        }
        return streak
    }

    private fun computeCurrentUlcerEpisodeDays(ulcers: List<UlcerEntity>, fullSeries: List<DailyRecordSnapshot>): Int {
        val active = ulcers.filter { it.isActive }
        val todayIso = AppDate.today().toIso()
        if (active.isNotEmpty()) {
            val earliest = active.minOf { it.appearedDateIso }
            return maxOf(1, AppDate.daysBetweenIso(earliest, todayIso) + 1)
        }
        var days = 0
        for (i in fullSeries.indices.reversed()) {
            val cnt = fullSeries[i].ulcerLog?.activeUlcerCount
            if (cnt == null) {
                if (i == fullSeries.lastIndex) continue else break
            }
            if (cnt > 0) days++ else break
        }
        return days
    }

    fun testHypothesis(
        data: AllHealthData,
        exposure: HypothesisExposure,
        outcome: HypothesisOutcome,
        lagDays: Int,
        poorBowelThreshold: Int = 50
    ): HypothesisAnalysisResult {
        val series = buildDailySeries(data)
        if (outcome == HypothesisOutcome.HEALING_DURATION) {
            val healed = data.ulcers.filter { !it.isActive && it.healedDateIso != null }
            val pairs = healed.mapNotNull { u ->
                val startIdx = series.indexOfFirst { it.dateIso == u.appearedDateIso }
                if (startIdx < 0) return@mapNotNull null
                val expIdx = (startIdx - lagDays).coerceIn(0, series.lastIndex)
                val x = extractExposure(series[expIdx], exposure, poorBowelThreshold) ?: return@mapNotNull null
                val duration = maxOf(1, AppDate.daysBetweenIso(u.appearedDateIso, u.healedDateIso!!)).toDouble()
                Triple(u.code, x, duration)
            }
            val exposed = pairs.filter { it.second > 0.5 }.map { it.third }
            val unexposed = pairs.filter { it.second <= 0.5 }.map { it.third }
            val corr = if (pairs.size >= 3) StatisticsMath.computeCorrelation(
                exposure.label, outcome.label, pairs.map { it.second to it.third }
            ) else null
            val summary = when {
                pairs.size < 4 -> "Not enough healed ulcers with paired exposure data (n = ${pairs.size}) to evaluate healing duration."
                exposed.isEmpty() || unexposed.isEmpty() -> "All ${pairs.size} healed ulcers fell into one group (${if (exposed.isNotEmpty()) "exposed" else "unexposed"}), so comparison is not yet possible."
                else -> "Across ${pairs.size} healed ulcers, average healing lasted ${fmt1(exposed.average())} days with '${exposure.label.lowercase()}' vs ${fmt1(unexposed.average())} days without. Observational only."
            }
            return HypothesisAnalysisResult(
                exposure = exposure,
                outcome = outcome,
                lagDays = lagDays,
                n = pairs.size,
                correlation = corr,
                exposedGroupAvg = exposed.takeIf { it.isNotEmpty() }?.average(),
                unexposedGroupAvg = unexposed.takeIf { it.isNotEmpty() }?.average(),
                exposedCount = exposed.size,
                unexposedCount = unexposed.size,
                plainLanguageSummary = summary,
                chartPoints = pairs.map { it.first to (it.second to it.third) }
            )
        }

        val triples = mutableListOf<Triple<String, Double, Double>>()
        for (i in series.indices) {
            val j = i + lagDays
            if (j !in series.indices) continue
            val x = extractExposure(series[i], exposure, poorBowelThreshold) ?: continue
            val y = extractOutcome(series[j], outcome) ?: continue
            triples.add(Triple(series[i].dateIso.substring(5), x, y))
        }
        val exposed = triples.filter { it.second > 0.5 }.map { it.third }
        val unexposed = triples.filter { it.second <= 0.5 }.map { it.third }
        val corr = if (triples.size >= 3) {
            StatisticsMath.computeCorrelation(exposure.label, "${outcome.label} (+${lagDays}d)", triples.map { it.second to it.third })
        } else null

        val summary = buildHypothesisSummary(exposure, outcome, lagDays, triples.size, exposed, unexposed, corr)
        return HypothesisAnalysisResult(
            exposure = exposure,
            outcome = outcome,
            lagDays = lagDays,
            n = triples.size,
            correlation = corr,
            exposedGroupAvg = exposed.takeIf { it.isNotEmpty() }?.average(),
            unexposedGroupAvg = unexposed.takeIf { it.isNotEmpty() }?.average(),
            exposedCount = exposed.size,
            unexposedCount = unexposed.size,
            plainLanguageSummary = summary,
            chartPoints = triples.takeLast(30).map { it.first to (it.second to it.third) }
        )
    }

    private fun extractExposure(s: DailyRecordSnapshot, exposure: HypothesisExposure, threshold: Int): Double? {
        if (!s.bowelSummary.hasExplicitData) return null
        return when (exposure) {
            HypothesisExposure.POOR_BOWEL -> if ((s.bowelSummary.healthScore ?: 100) < threshold) 1.0 else 0.0
            HypothesisExposure.CONSTIPATION_EPISODE -> if ((s.bowelSummary.healthScore ?: 100) < threshold) 1.0 else 0.0
            HypothesisExposure.HARD_STOOLS -> if (s.bowelSummary.hardStoolCount > 0) 1.0 else 0.0
            HypothesisExposure.INCOMPLETE_EVACUATION -> if (s.bowelSummary.incompleteEvacuationCount > 0) 1.0 else 0.0
            HypothesisExposure.LOW_BM_FREQUENCY -> if (s.bowelSummary.totalBms == 0 && s.bowelSummary.noBmRecorded) 1.0 else 0.0
        }
    }

    private fun extractOutcome(s: DailyRecordSnapshot, outcome: HypothesisOutcome): Double? = when (outcome) {
        HypothesisOutcome.NEW_ULCERS -> {
            if (s.ulcerLog == null && s.newUlcerCount == 0) null
            else if (s.newUlcerCount > 0 || s.ulcerLog?.changeFromYesterday == UlcerChange.NEW_ULCERS.key) 1.0 else 0.0
        }
        HypothesisOutcome.ULCER_SEVERITY -> s.ulcerSeverityNumeric
        HypothesisOutcome.ULCER_PAIN -> s.ulcerPainNumeric
        HypothesisOutcome.ULCER_COUNT -> s.activeUlcerCountNumeric
        HypothesisOutcome.HEALING_DURATION -> null
    }

    private fun buildHypothesisSummary(
        exposure: HypothesisExposure,
        outcome: HypothesisOutcome,
        lagDays: Int,
        n: Int,
        exposed: List<Double>,
        unexposed: List<Double>,
        corr: CorrelationResult?
    ): String {
        val lagText = if (lagDays == 0) "on the same day" else "$lagDays day${if (lagDays == 1) "" else "s"} later"
        if (n < 7) {
            return "Insufficient data (n = $n paired days) to evaluate ${exposure.label.lowercase()} vs ${outcome.label.lowercase()} $lagText. Keep logging to build statistical power."
        }
        if (exposed.isEmpty() || unexposed.isEmpty()) {
            return "Across $n paired days, all observations fell in a single exposure group. More varied days are needed for a comparison."
        }
        val diff = exposed.average() - unexposed.average()
        val rho = corr?.spearmanRho ?: corr?.pearsonR
        val rhoText = rho?.let { String.format(java.util.Locale.US, "ρ = %.2f", it) } ?: "unavailable"
        return when {
            abs(diff) < 0.08 && (rho == null || abs(rho) < 0.15) ->
                "No meaningful observed difference $lagText (n = $n, $rhoText). Exposed mean: ${fmt2(exposed.average())} vs unexposed: ${fmt2(unexposed.average())}. Observational only."
            diff > 0 ->
                "${outcome.label} appears higher $lagText after '${exposure.label.lowercase()}' (mean ${fmt2(exposed.average())} vs ${fmt2(unexposed.average())}, $rhoText, n = $n). This does not prove causation."
            else ->
                "${outcome.label} appears lower $lagText after '${exposure.label.lowercase()}' (mean ${fmt2(exposed.average())} vs ${fmt2(unexposed.average())}, $rhoText, n = $n). This does not prove causation."
        }
    }

    private fun generateInsights(
        filtered: List<DailyRecordSnapshot>,
        bowelVsSeverity: CorrelationResult,
        strongestLag: LagResult?,
        normalGroup: GroupComparisonStats,
        poorGroup: GroupComparisonStats,
        episodes: List<PoorBowelEpisode>,
        consecutivePoor: Int
    ): List<InsightItem> {
        val insights = mutableListOf<InsightItem>()
        val period = if (filtered.isNotEmpty()) "${filtered.first().dateIso} to ${filtered.last().dateIso}" else "No data yet"

        if (consecutivePoor >= 2) {
            insights.add(
                InsightItem(
                    id = "streak_poor",
                    title = "Ongoing low bowel-function streak",
                    detail = "Your bowel function score has remained below threshold for $consecutivePoor consecutive logged days.",
                    observationWindow = period,
                    tone = InsightTone.CAUTION
                )
            )
        }

        if (bowelVsSeverity.n < 7) {
            insights.add(
                InsightItem(
                    id = "insufficient_data",
                    title = "Insufficient data to identify a reliable pattern",
                    detail = "Only ${bowelVsSeverity.n} paired days with both bowel and ulcer records are available. Aim for at least 14–30 days for meaningful observational comparison.",
                    observationWindow = "$period · n = ${bowelVsSeverity.n}",
                    tone = InsightTone.INFO
                )
            )
            return insights
        }

        val rPrimary = bowelVsSeverity.spearmanRho ?: bowelVsSeverity.pearsonR
        if (rPrimary != null) {
            if (rPrimary <= -0.25) {
                insights.add(
                    InsightItem(
                        id = "same_day_inverse",
                        title = "Lower bowel scores coincide with higher ulcer severity",
                        detail = String.format(
                            java.util.Locale.US,
                            "Same-day Spearman ρ = %.2f (%s inverse association, n = %d). Correlation does not establish causation.",
                            rPrimary, bowelVsSeverity.strength.lowercase(), bowelVsSeverity.n
                        ),
                        observationWindow = "$period · n = ${bowelVsSeverity.n}",
                        tone = InsightTone.CAUTION
                    )
                )
            } else if (abs(rPrimary) < 0.15) {
                insights.add(
                    InsightItem(
                        id = "no_meaningful",
                        title = "No meaningful same-day association detected",
                        detail = String.format(
                            java.util.Locale.US,
                            "Same-day Spearman ρ = %.2f across n = %d paired days. Check lag analysis in case a delayed pattern exists.",
                            rPrimary, bowelVsSeverity.n
                        ),
                        observationWindow = "$period · n = ${bowelVsSeverity.n}",
                        tone = InsightTone.NEUTRAL
                    )
                )
            }
        }

        if (strongestLag != null) {
            val lr = strongestLag.correlation.spearmanRho ?: strongestLag.correlation.pearsonR
            if (lr != null && abs(lr) >= 0.25) {
                val lagText = if (strongestLag.lagDays == 0) "same day" else "${strongestLag.lagDays}-day lag"
                insights.add(
                    InsightItem(
                        id = "strongest_lag",
                        title = "Strongest observed association at $lagText",
                        detail = String.format(
                            java.util.Locale.US,
                            "Spearman ρ = %.2f (n = %d pairs). Strongest lag reflects observation only, not biological proof.",
                            lr, strongestLag.correlation.n
                        ),
                        observationWindow = "$period · lag ${strongestLag.lagDays}d",
                        tone = InsightTone.INFO
                    )
                )
            }
        }

        if (normalGroup.dayCount >= 3 && poorGroup.dayCount >= 3) {
            val ns = normalGroup.avgUlcerSeverity ?: 0.0
            val ps = poorGroup.avgUlcerSeverity ?: 0.0
            if (ps - ns >= 0.25) {
                insights.add(
                    InsightItem(
                        id = "group_diff",
                        title = "Ulcer severity appears lower on satisfactory bowel days",
                        detail = String.format(
                            java.util.Locale.US,
                            "Mean severity %.2f on normal days (n = %d) vs %.2f on poor days (n = %d).",
                            ns, normalGroup.dayCount, ps, poorGroup.dayCount
                        ),
                        observationWindow = "$period",
                        tone = InsightTone.POSITIVE
                    )
                )
            }
        }

        if (episodes.isNotEmpty()) {
            val withNewOrWorse = episodes.count { it.newUlcersDuring > 0 || it.newUlcersAfterWindow > 0 || it.worsenedDuringOrAfter }
            insights.add(
                InsightItem(
                    id = "episodes_summary",
                    title = "$withNewOrWorse of ${episodes.size} poor-bowel episodes overlapped ulcer activity",
                    detail = "Observed during or within 3 days after consecutive low bowel-function days. Other factors (sleep, stress, diet) may also contribute.",
                    observationWindow = "$period · ${episodes.size} episode(s)",
                    tone = InsightTone.INFO
                )
            )
        }

        return insights
    }

    private fun fmt1(v: Double): String = String.format(java.util.Locale.US, "%.1f", v)
    private fun fmt2(v: Double): String = String.format(java.util.Locale.US, "%.2f", v)
}
