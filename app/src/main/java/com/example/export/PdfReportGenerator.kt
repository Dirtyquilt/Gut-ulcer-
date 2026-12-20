package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.repository.AllHealthData
import com.example.domain.FullAnalyticsReport
import com.example.util.AppDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Generates a physician-friendly, multi-page longitudinal PDF report using Android native PdfDocument.
 */
object PdfReportGenerator {

    private const val PAGE_W = 595 // A4 width in pt
    private const val PAGE_H = 842 // A4 height in pt
    private const val MARGIN = 40f

    suspend fun generateAndCreateShareIntent(
        context: Context,
        data: AllHealthData,
        report: FullAnalyticsReport
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "gut_ulcer_report_${AppDate.today().toIso()}.pdf")

            val doc = PdfDocument()
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            var canvas = page.canvas
            var y = MARGIN

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1D5C75")
                textSize = 20f
                isFakeBoldText = true
            }
            val h2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#162027")
                textSize = 13f
                isFakeBoldText = true
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2A3640")
                textSize = 10f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#60707D")
                textSize = 8.5f
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D5E0E6")
                strokeWidth = 1f
            }

            fun newPageIfNeeded(spaceNeeded: Float) {
                if (y + spaceNeeded > PAGE_H - MARGIN) {
                    canvas.drawText("Page $pageNum  ·  Gut & Ulcer Tracker (Personal Observational Report)", MARGIN, PAGE_H - 18f, mutedPaint)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                    canvas = page.canvas
                    y = MARGIN
                }
            }

            fun sectionHeader(title: String) {
                newPageIfNeeded(34f)
                y += 10f
                canvas.drawText(title, MARGIN, y, h2Paint)
                y += 5f
                canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint)
                y += 14f
            }

            // Title block
            canvas.drawText("Gut & Ulcer Tracker", MARGIN, y + 18f, titlePaint)
            y += 32f
            canvas.drawText("Longitudinal Personal Health Monitoring Report", MARGIN, y, h2Paint)
            y += 15f
            canvas.drawText("Generated: ${AppDate.today().fullLabel()}  ·  Local private record (non-diagnostic)", MARGIN, y, mutedPaint)
            y += 14f

            // 1 & 2. Tracking duration & total recorded days
            sectionHeader("1. Tracking Overview & Data Completeness")
            val span = if (report.rangeStartIso != null && report.rangeEndIso != null) {
                "${report.rangeStartIso} to ${report.rangeEndIso} (${report.totalCalendarDaysInRange} calendar days)"
            } else "No records logged yet"
            canvas.drawText("Tracking period: $span", MARGIN, y, bodyPaint); y += 14f
            canvas.drawText("Recorded bowel days: ${report.recordedBowelDays}  |  Recorded ulcer days: ${report.recordedUlcerDays}  |  Paired days: ${report.pairedDays}", MARGIN, y, bodyPaint); y += 14f
            canvas.drawText("Missing days remain missing and are never imputed as zero symptoms.", MARGIN, y, mutedPaint); y += 12f

            // 3. Bowel statistics
            sectionHeader("2. Bowel Movement Statistics")
            val scores = report.timeline.mapNotNull { it.bowelSummary.healthScore?.toDouble() }
            val totalBms = report.timeline.sumOf { it.bowelSummary.totalBms }
            val noBmDays = report.timeline.count { it.bowelSummary.noBmRecorded }
            val hardCount = report.timeline.sumOf { it.bowelSummary.hardStoolCount }
            val looseCount = report.timeline.sumOf { it.bowelSummary.softOrLooseCount }
            val strainCount = report.timeline.sumOf { it.bowelSummary.strainingCount }
            val incompCount = report.timeline.sumOf { it.bowelSummary.incompleteEvacuationCount }
            canvas.drawText("Mean bowel health score (0–100): ${scores.takeIf { it.isNotEmpty() }?.average()?.fmt1() ?: "N/A"}", MARGIN, y, bodyPaint); y += 14f
            canvas.drawText("Total bowel movements logged: $totalBms  |  Explicit no-BM days: $noBmDays", MARGIN, y, bodyPaint); y += 14f
            canvas.drawText("Hard stools: $hardCount  |  Soft/loose: $looseCount  |  Straining events: $strainCount  |  Incomplete: $incompCount", MARGIN, y, bodyPaint); y += 12f

            // 4. Ulcer statistics
            sectionHeader("3. Oral Ulcer Statistics")
            val us = report.ulcerStats
            canvas.drawText("Total tracked ulcers: ${us.totalTrackedUlcers} (Active: ${us.activeUlcersCount}, Healed: ${us.healedUlcersCount})", MARGIN, y, bodyPaint); y += 14f
            canvas.drawText("Average healing duration: ${us.averageHealingDays?.fmt1()?.let { "$it days" } ?: "N/A"}  |  Max simultaneous ulcers: ${us.maxSimultaneousUlcers}", MARGIN, y, bodyPaint); y += 14f
            canvas.drawText("Explicit ulcer-free days: ${us.ulcerFreeDaysRecorded} / ${us.totalDaysWithUlcerData} recorded ulcer days", MARGIN, y, bodyPaint); y += 14f
            us.recurrencesPer30TrackedDays?.let {
                canvas.drawText("Observed recurrence rate: ${it.fmt1()} new ulcers per 30 tracked days", MARGIN, y, bodyPaint); y += 14f
            }

            // 5. Daily comparison graph
            sectionHeader("4. Daily Bowel Score & Ulcer Severity Timeline")
            newPageIfNeeded(135f)
            drawTimelineChart(canvas, MARGIN, y, PAGE_W - 2 * MARGIN, 110f, report)
            y += 125f

            // 6. Lag correlation results
            sectionHeader("5. Same-Day & Time-Lag Correlations")
            canvas.drawText("Lag   |  n   |  Pearson r (95% CI)        |  Spearman rho  |  Strength", MARGIN, y, mutedPaint); y += 13f
            report.lagResults.forEach { lr ->
                newPageIfNeeded(16f)
                val c = lr.correlation
                val pText = c.pearsonR?.fmt2() ?: "—"
                val ci = if (c.pearsonCiLow != null && c.pearsonCiHigh != null) {
                    "[${c.pearsonCiLow.fmt2()}, ${c.pearsonCiHigh.fmt2()}]"
                } else "[—, —]"
                val sText = c.spearmanRho?.fmt2() ?: "—"
                canvas.drawText(
                    String.format(Locale.US, "%-5s | %-4d | %-5s %-19s | %-13s | %s", "${lr.lagDays}d", c.n, pText, ci, sText, c.strength),
                    MARGIN, y, bodyPaint
                )
                y += 13f
            }
            newPageIfNeeded(95f)
            y += 6f
            drawLagBarChart(canvas, MARGIN, y, PAGE_W - 2 * MARGIN, 72f, report)
            y += 86f

            // 7. Episodes
            sectionHeader("6. Consecutive Poor-Bowel-Function Episodes")
            if (report.episodes.isEmpty()) {
                canvas.drawText("No consecutive poor-bowel episodes detected under current criteria.", MARGIN, y, bodyPaint); y += 14f
            } else {
                report.episodes.take(12).forEach { ep ->
                    newPageIfNeeded(18f)
                    canvas.drawText(
                        "${ep.startDateIso} to ${ep.endDateIso} (${ep.durationDays}d, avg ${ep.avgScore.fmt0()}): " +
                            "${ep.newUlcersDuring} new during, ${ep.newUlcersAfterWindow} within ${report.episodeWindowDays}d after, worsened=${ep.worsenedDuringOrAfter}",
                        MARGIN, y, bodyPaint
                    )
                    y += 13f
                }
            }

            // 8. Normal vs Poor comparison
            sectionHeader("7. Normal vs Poor Bowel-Function Day Comparison")
            val ng = report.normalGroup
            val pg = report.poorGroup
            canvas.drawText("Metric                     | Normal (score ≥70, n=${ng.dayCount}) | Poor (n=${pg.dayCount})", MARGIN, y, mutedPaint); y += 13f
            canvas.drawText("Avg ulcer severity (0–3)   | ${ng.avgUlcerSeverity.fmt2OrDash().padEnd(24)} | ${pg.avgUlcerSeverity.fmt2OrDash()}", MARGIN, y, bodyPaint); y += 13f
            canvas.drawText("Avg ulcer pain (0–10)      | ${ng.avgUlcerPain.fmt2OrDash().padEnd(24)} | ${pg.avgUlcerPain.fmt2OrDash()}", MARGIN, y, bodyPaint); y += 13f
            canvas.drawText("Avg active ulcer count     | ${ng.avgActiveUlcerCount.fmt2OrDash().padEnd(24)} | ${pg.avgActiveUlcerCount.fmt2OrDash()}", MARGIN, y, bodyPaint); y += 13f
            canvas.drawText("New ulcer rate (%)         | ${ng.newUlcerRatePercent.fmt1OrDash().padEnd(24)} | ${pg.newUlcerRatePercent.fmt1OrDash()}", MARGIN, y, bodyPaint); y += 13f
            canvas.drawText("Ulcer-free day rate (%)    | ${ng.ulcerFreeRatePercent.fmt1OrDash().padEnd(24)} | ${pg.ulcerFreeRatePercent.fmt1OrDash()}", MARGIN, y, bodyPaint); y += 13f

            // 9. Contextual variables & medications
            sectionHeader("8. Contextual Variables & Medications")
            val activeMeds = data.medications.size
            canvas.drawText("Logged medications/supplements: $activeMeds", MARGIN, y, bodyPaint); y += 14f
            report.confounders.filter { it.nBowel >= 3 || it.nUlcer >= 3 }.take(8).forEach { cf ->
                newPageIfNeeded(16f)
                canvas.drawText(
                    "${cf.variableName.padEnd(22)}  ρ(bowel)=${cf.rWithBowel.fmt2OrDash()} (n=${cf.nBowel})  |  ρ(ulcer)=${cf.rWithUlcerSeverity.fmt2OrDash()} (n=${cf.nUlcer})",
                    MARGIN, y, bodyPaint
                )
                y += 13f
            }

            // 10. Statistical limitations & safety disclaimer
            sectionHeader("9. Statistical Limitations & Clinical Safety Note")
            val notes = listOf(
                "• This report summarizes personal observational self-tracking and is NOT a medical diagnosis.",
                "• Correlations and time lags reflect co-occurrence only and do not establish biological causation.",
                "• Repeated daily observations are autocorrelated; sample sizes below 14–30 days yield wide uncertainty.",
                "• Please seek clinical evaluation for oral ulcers lasting more than 2 weeks, severe pain, fever,",
                "  unintended weight loss, blood in stool, or persistent changes in bowel habits."
            )
            notes.forEach { line ->
                newPageIfNeeded(15f)
                canvas.drawText(line, MARGIN, y, bodyPaint)
                y += 13f
            }

            canvas.drawText("Page $pageNum  ·  Gut & Ulcer Tracker (Personal Observational Report)", MARGIN, PAGE_H - 18f, mutedPaint)
            doc.finishPage(page)

            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Gut & Ulcer Tracker Report (${AppDate.today().toIso()})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun drawTimelineChart(
        canvas: android.graphics.Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        report: FullAnalyticsReport
    ) {
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F7F9")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D2DCE2")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val bowelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E7E5A")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val ulcerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B93832")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4F5E69")
            textSize = 8f
        }

        canvas.drawRect(left, top, left + width, top + height, boxPaint)
        canvas.drawRect(left, top, left + width, top + height, borderPaint)

        val pts = report.timeline
        if (pts.size < 2) {
            canvas.drawText("Insufficient days logged to plot timeline.", left + 12f, top + height / 2f, legendPaint)
            return
        }

        val padX = 10f
        val padY = 14f
        val innerW = width - padX * 2
        val innerH = height - padY * 2 - 10f

        var prevBx: Float? = null
        var prevBy: Float? = null
        var prevUx: Float? = null
        var prevUy: Float? = null

        pts.forEachIndexed { idx, s ->
            val x = left + padX + innerW * idx / (pts.size - 1).coerceAtLeast(1)
            val bScore = s.bowelSummary.healthScore
            if (bScore != null) {
                val y = top + padY + innerH * (1f - (bScore / 100f))
                if (prevBx != null && prevBy != null) canvas.drawLine(prevBx!!, prevBy!!, x, y, bowelPaint)
                else canvas.drawCircle(x, y, 2f, bowelPaint)
                prevBx = x; prevBy = y
            } else {
                prevBx = null; prevBy = null
            }

            val uSev = s.ulcerSeverityNumeric
            if (uSev != null) {
                val y = top + padY + innerH * (1f - (uSev.toFloat() / 3f))
                if (prevUx != null && prevUy != null) canvas.drawLine(prevUx!!, prevUy!!, x, y, ulcerPaint)
                else canvas.drawCircle(x, y, 2f, ulcerPaint)
                prevUx = x; prevUy = y
            } else {
                prevUx = null; prevUy = null
            }
        }
        canvas.drawText("Green: Bowel health score (0–100)   |   Red: Ulcer severity (0–3)   |   Gaps = missing data", left + 8f, top + height - 5f, legendPaint)
    }

    private fun drawLagBarChart(
        canvas: android.graphics.Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        report: FullAnalyticsReport
    ) {
        val midY = top + height / 2f
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#9AA9B5"); strokeWidth = 1f }
        val barPos = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D5C75") }
        val barNeg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#62468F") }
        val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4F5E69"); textSize = 8f }

        canvas.drawLine(left, midY, left + width, midY, axisPaint)
        val lags = report.lagResults
        if (lags.isEmpty()) return
        val slotW = width / lags.size
        lags.forEachIndexed { i, lr ->
            val r = (lr.correlation.spearmanRho ?: lr.correlation.pearsonR ?: 0.0).toFloat()
            val barH = (r * (height / 2f - 14f))
            val cx = left + slotW * i + slotW / 2f
            val bw = slotW * 0.45f
            val paint = if (r >= 0f) barPos else barNeg
            if (r >= 0f) canvas.drawRect(cx - bw / 2f, midY - barH, cx + bw / 2f, midY, paint)
            else canvas.drawRect(cx - bw / 2f, midY, cx + bw / 2f, midY - barH, paint)
            canvas.drawText("${lr.lagDays}d", cx - 6f, top + height - 2f, lbl)
        }
    }

    private fun Double.fmt0(): String = String.format(Locale.US, "%.0f", this)
    private fun Double.fmt1(): String = String.format(Locale.US, "%.1f", this)
    private fun Double.fmt2(): String = String.format(Locale.US, "%.2f", this)
    private fun Double?.fmt1OrDash(): String = this?.fmt1() ?: "—"
    private fun Double?.fmt2OrDash(): String = this?.fmt2() ?: "—"
}
