package com.example

import com.example.data.local.BowelEntry
import com.example.data.local.DailyContext
import com.example.data.local.DailyUlcerLog
import com.example.data.local.UlcerEntity
import com.example.data.model.BowelPreset
import com.example.data.repository.AllHealthData
import com.example.domain.AnalyticsEngine
import com.example.domain.BowelScorer
import com.example.domain.HypothesisExposure
import com.example.domain.HypothesisOutcome
import com.example.domain.StatisticsMath
import com.example.export.BackupManager
import com.example.export.CsvExportManager
import com.example.util.AppDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsAndScoringUnitTest {

    @Test
    fun `appDate leap year and epochDay round trip`() {
        assertTrue(AppDate.isLeapYear(2024))
        assertTrue(!AppDate.isLeapYear(2025))
        val d = AppDate(2026, 12, 19)
        assertEquals(d, AppDate.fromEpochDay(d.toEpochDay()))
        assertEquals("2026-12-19", d.toIso())
        assertEquals(AppDate(2026, 12, 22), d.plusDays(3))
        assertEquals(3L, AppDate.daysBetween(d, AppDate(2026, 12, 22)))
    }

    @Test
    fun `bowelScorer keeps missing days null and no-BM explicit`() {
        val missing = BowelScorer.summarizeDay("2026-12-01", emptyList(), null)
        assertNull(missing.healthScore)
        assertTrue(!missing.hasExplicitData)

        val noBm = BowelScorer.summarizeDay(
            "2026-12-02",
            listOf(BowelEntry(dateIso = "2026-12-02", timestampMillis = 1L, timeSlot = "NIGHT", preset = BowelPreset.NO_BM.key, isNoBm = true)),
            null
        )
        assertTrue(noBm.hasExplicitData)
        assertTrue(noBm.noBmRecorded)
        assertEquals(20, noBm.healthScore)
    }

    @Test
    fun `multiple BMs average quality rather than inflating score`() {
        val e1 = BowelEntry(dateIso = "2026-12-03", timestampMillis = 1L, timeSlot = "MORNING", preset = BowelPreset.NORMAL.key, bristolType = 4, satisfaction = 4, straining = "NONE", incompleteEvacuation = false)
        val e2 = BowelEntry(dateIso = "2026-12-03", timestampMillis = 2L, timeSlot = "AFTERNOON", preset = BowelPreset.HARD_DIFFICULT.key, bristolType = 1, satisfaction = 1, straining = "SEVERE", incompleteEvacuation = true)
        val singleGood = BowelScorer.summarizeDay("2026-12-03", listOf(e1), null)
        val mixedTwo = BowelScorer.summarizeDay("2026-12-03", listOf(e1, e2), null)
        assertTrue((mixedTwo.healthScore ?: 0) < (singleGood.healthScore ?: 0))
        assertEquals(2, mixedTwo.totalBms)
    }

    @Test
    fun `pearson and spearman detect strong inverse lagged correlation`() {
        val start = AppDate(2026, 11, 1)
        val bowels = mutableListOf<BowelEntry>()
        val ulcerLogs = mutableListOf<DailyUlcerLog>()
        val scores = listOf(90, 90, 25, 25, 25, 85, 90, 90, 20, 20, 88, 90, 30, 25, 85, 90, 88, 25, 25, 90)
        // Create delayed ulcer spike 2 days after poor bowel score
        for (i in scores.indices) {
            val dIso = start.plusDays(i).toIso()
            val poor = scores[i] < 45
            bowels.add(
                BowelEntry(
                    dateIso = dIso,
                    timestampMillis = i.toLong() + 1,
                    timeSlot = "MORNING",
                    preset = if (poor) BowelPreset.HARD_DIFFICULT.key else BowelPreset.NORMAL.key,
                    isNoBm = false,
                    bristolType = if (poor) 1 else 4,
                    satisfaction = if (poor) 1 else 5,
                    straining = if (poor) "SEVERE" else "NONE",
                    incompleteEvacuation = poor
                )
            )
            val prev2Poor = i >= 2 && scores[i - 2] < 45
            ulcerLogs.add(
                DailyUlcerLog(
                    dateIso = dIso,
                    timestampMillis = i.toLong() + 1,
                    activeUlcerCount = if (prev2Poor) 2 else 0,
                    overallPain = if (prev2Poor) 7 else 0,
                    overallSeverity = if (prev2Poor) "SEVERE" else "NONE",
                    changeFromYesterday = if (prev2Poor) "WORSENED" else "NO_ULCERS"
                )
            )
        }
        val data = AllHealthData(bowelEntries = bowels, dailyUlcerLogs = ulcerLogs)
        val report = AnalyticsEngine.analyze(data, poorBowelThreshold = 50, episodeMinDays = 2, episodeWindowDays = 3)
        assertNotNull(report.strongestLag)
        assertEquals(2, report.strongestLag?.lagDays)
        assertTrue((report.strongestLag?.correlation?.spearmanRho ?: 0.0) < -0.7)
        assertTrue(report.episodes.isNotEmpty())
        assertTrue((report.poorGroup.avgUlcerSeverity ?: 0.0) >= 0.0)

        val hyp = AnalyticsEngine.testHypothesis(data, HypothesisExposure.POOR_BOWEL, HypothesisOutcome.ULCER_SEVERITY, lagDays = 2)
        assertTrue((hyp.exposedGroupAvg ?: 0.0) > (hyp.unexposedGroupAvg ?: 0.0))
    }

    @Test
    fun `spearman handles ties and OLS guards against overfitting`() {
        val rho = StatisticsMath.spearmanRho(listOf(1.0, 2.0, 2.0, 4.0, 5.0), listOf(10.0, 20.0, 20.0, 40.0, 50.0))
        assertNotNull(rho)
        assertTrue(rho!! > 0.99)

        val ols = StatisticsMath.fitExploratoryOls(listOf("A", "B", "C"), listOf(doubleArrayOf(1.0, 2.0, 3.0)), listOf(1.0))
        assertNotNull(ols.skippedReason)
    }

    @Test
    fun `csv export escapes commas and quotes properly`() {
        val data = AllHealthData(
            bowelEntries = listOf(BowelEntry(id = 1, dateIso = "2026-12-01", timestampMillis = 100L, timeSlot = "MORNING", preset = "NORMAL", bristolType = 4, satisfaction = 4, notes = "Note, with \"comma\"")),
            dailyUlcerLogs = listOf(DailyUlcerLog(dateIso = "2026-12-01", timestampMillis = 100L, activeUlcerCount = 0, overallPain = 0, overallSeverity = "NONE", changeFromYesterday = "NO_ULCERS")),
            ulcers = listOf(UlcerEntity(id = 1, code = "Ulcer A", location = "INNER_LOWER_LIP", appearedDateIso = "2026-12-02", healedDateIso = "2026-12-08", isActive = false)),
            contexts = listOf(DailyContext(dateIso = "2026-12-01", updatedAtMillis = 100L, waterLitres = 2.5, stress = 4))
        )
        val csvBowel = CsvExportManager.buildIndividualBowelCsv(data)
        assertTrue(csvBowel.contains("\"Note, with \"\"comma\"\"\""))
        assertTrue(CsvExportManager.buildIndividualUlcersCsv(data).contains("Ulcer A"))
    }
}
