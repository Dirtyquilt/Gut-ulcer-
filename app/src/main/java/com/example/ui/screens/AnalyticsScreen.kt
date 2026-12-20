package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AnalyticsEngine
import com.example.domain.CorrelationResult
import com.example.domain.DateRangePreset
import com.example.domain.FullAnalyticsReport
import com.example.domain.HypothesisAnalysisResult
import com.example.domain.HypothesisExposure
import com.example.domain.HypothesisOutcome
import com.example.domain.InsightTone
import com.example.ui.HypothesisQuery
import com.example.ui.RangeSelection
import com.example.ui.components.ChipSelectRow
import com.example.ui.components.CombinedTimelineChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GroupComparisonBars
import com.example.ui.components.HypothesisComparisonBars
import com.example.ui.components.LagCorrelationBarChart
import com.example.ui.components.LegendDot
import com.example.ui.components.MedicalNoteStrip
import com.example.ui.components.MetricStatBlock
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.MetricSmallMono
import com.example.ui.theme.TrackerTheme
import com.example.util.AppDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    report: FullAnalyticsReport,
    rangeSelection: RangeSelection,
    hypothesisQuery: HypothesisQuery,
    hypothesisResult: HypothesisAnalysisResult,
    poorThreshold: Int,
    episodeMinDays: Int,
    episodeWindowDays: Int,
    onSelectRange: (DateRangePreset) -> Unit,
    onSetCustomRange: (String, String) -> Unit,
    onUpdateHypothesis: (HypothesisExposure, HypothesisOutcome, Int) -> Unit,
    onUpdateCriteria: (Int, Int, Int) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Episodes", "Factors", "My Hypothesis", "Insights")
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    // Series toggles for timeline chart
    var showBowel by remember { mutableStateOf(true) }
    var showSeverity by remember { mutableStateOf(true) }
    var showCount by remember { mutableStateOf(true) }
    var showRoll7 by remember { mutableStateOf(false) }
    var showRoll30 by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Analytics", style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.testTag("analytics_export_csv")
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onExportPdf,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.testTag("analytics_export_pdf")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Date range chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(DateRangePreset.entries) { preset ->
                    FilterChip(
                        selected = rangeSelection.preset == preset,
                        onClick = {
                            if (preset == DateRangePreset.CUSTOM) showCustomRangeDialog = true
                            else onSelectRange(preset)
                        },
                        label = { Text(preset.label) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("analytics_tab_${title.lowercase().replace(" ", "_")}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Sample size & completeness strip
                item {
                    SurfaceSummaryStrip(
                        bowelDays = report.recordedBowelDays,
                        ulcerDays = report.recordedUlcerDays,
                        pairedDays = report.pairedDays,
                        totalDays = report.totalCalendarDaysInRange
                    )
                }

                if (report.pairedDays < 7 && activeTab != 3) {
                    item {
                        MedicalNoteStrip(
                            text = "Minimum-data warning: only ${report.pairedDays} paired day(s) logged with both bowel and ulcer data. " +
                                "Collect at least 14–30 days before drawing patterns. Missing days are never treated as zero.",
                            isCaution = true
                        )
                    }
                }

                when (activeTab) {
                    0 -> {
                        // Combined timeline graph
                        item {
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Daily correlation timeline",
                                    subtitle = "Select variables to display · Gaps = missing data"
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(showBowel, { showBowel = !showBowel }, { Text("Bowel", style = MaterialTheme.typography.labelSmall) })
                                    FilterChip(showSeverity, { showSeverity = !showSeverity }, { Text("Severity", style = MaterialTheme.typography.labelSmall) })
                                    FilterChip(showCount, { showCount = !showCount }, { Text("Count", style = MaterialTheme.typography.labelSmall) })
                                    FilterChip(showRoll7, { showRoll7 = !showRoll7 }, { Text("7d avg", style = MaterialTheme.typography.labelSmall) })
                                    FilterChip(showRoll30, { showRoll30 = !showRoll30 }, { Text("30d avg", style = MaterialTheme.typography.labelSmall) })
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (showBowel) LegendDot("Bowel (0–100)", sem.good)
                                    if (showSeverity) LegendDot("Severity (0–3)", sem.poor)
                                    if (showCount) LegendDot("Count bars", sem.trackingBlue)
                                }
                                Spacer(Modifier.height(8.dp))
                                if (report.timeline.size < 2) {
                                    EmptyStatePanel(
                                        icon = Icons.Outlined.Analytics,
                                        title = "Log at least 2 days to plot trends",
                                        message = "Your bowel scores, ulcer severity, counts, and rolling averages appear here automatically."
                                    )
                                } else {
                                    CombinedTimelineChart(
                                        snapshots = report.timeline,
                                        showBowel = showBowel,
                                        showSeverity = showSeverity,
                                        showCount = showCount,
                                        showRolling7 = showRoll7,
                                        showRolling30 = showRoll30
                                    )
                                }
                            }
                        }

                        // Same-day statistical correlations
                        item {
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Same-day correlations",
                                    subtitle = "Pearson r & Spearman ρ (with 95% CI)"
                                )
                                Spacer(Modifier.height(10.dp))
                                CorrelationRowCard("Bowel score vs Ulcer severity", report.bowelVsSeverity)
                                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                CorrelationRowCard("Bowel score vs Active count", report.bowelVsCount)
                                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                CorrelationRowCard("Bowel score vs Ulcer pain", report.bowelVsPain)
                                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                CorrelationRowCard("Bowel score vs New ulcer", report.bowelVsNewUlcer)
                            }
                        }

                        // Time-lag analysis
                        item {
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Time-lag analysis (0–7 days)",
                                    subtitle = "Does bowel score on day t correlate with ulcer severity on day t+k?"
                                )
                                Spacer(Modifier.height(10.dp))
                                LagCorrelationBarChart(
                                    lagResults = report.lagResults,
                                    strongestLagDays = report.strongestLag?.lagDays
                                )
                                Spacer(Modifier.height(10.dp))
                                report.strongestLag?.let { best ->
                                    val rho = best.correlation.spearmanRho ?: best.correlation.pearsonR
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "Strongest observed lag: %s (ρ = %.2f, n = %d). This does NOT prove a biological mechanism.",
                                            if (best.lagDays == 0) "Same day (0d)" else "+${best.lagDays} day(s)",
                                            rho ?: 0.0,
                                            best.correlation.n
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sem.analytics
                                    )
                                } ?: Text(
                                    "Need at least 5 paired observations at a lag to highlight the strongest lag.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    1 -> {
                        // Observation window selector for episodes
                        item {
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Episode detection settings",
                                    subtitle = "Poor day threshold: < $poorThreshold · Min length: $episodeMinDays day(s)"
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("Post-episode observation window", style = MaterialTheme.typography.labelMedium)
                                ChipSelectRow(
                                    items = listOf(1, 3, 7),
                                    selected = episodeWindowDays,
                                    labelOf = { "$it day${if (it == 1) "" else "s"}" },
                                    onSelect = { w -> onUpdateCriteria(poorThreshold, episodeMinDays, w) }
                                )
                            }
                        }

                        // Normal vs Poor comparison
                        item {
                            val ng = report.normalGroup
                            val pg = report.poorGroup
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Normal vs poor bowel days",
                                    subtitle = "Normal (≥70): n=${ng.dayCount} · Poor (<$poorThreshold): n=${pg.dayCount}"
                                )
                                Spacer(Modifier.height(12.dp))
                                GroupComparisonBars(
                                    label = "Avg ulcer severity (0–3)",
                                    normalValue = ng.avgUlcerSeverity,
                                    poorValue = pg.avgUlcerSeverity,
                                    maxValue = 3.0,
                                    formatValue = { String.format(Locale.US, "%.2f", it) }
                                )
                                Spacer(Modifier.height(10.dp))
                                GroupComparisonBars(
                                    label = "Avg ulcer pain (0–10)",
                                    normalValue = ng.avgUlcerPain,
                                    poorValue = pg.avgUlcerPain,
                                    maxValue = 10.0,
                                    formatValue = { String.format(Locale.US, "%.1f", it) }
                                )
                                Spacer(Modifier.height(10.dp))
                                GroupComparisonBars(
                                    label = "Avg active ulcer count",
                                    normalValue = ng.avgActiveUlcerCount,
                                    poorValue = pg.avgActiveUlcerCount,
                                    maxValue = 4.0,
                                    formatValue = { String.format(Locale.US, "%.2f", it) }
                                )
                                Spacer(Modifier.height(10.dp))
                                GroupComparisonBars(
                                    label = "New ulcer rate (%)",
                                    normalValue = ng.newUlcerRatePercent,
                                    poorValue = pg.newUlcerRatePercent,
                                    maxValue = 100.0,
                                    formatValue = { String.format(Locale.US, "%.0f%%", it) }
                                )
                                Spacer(Modifier.height(10.dp))
                                GroupComparisonBars(
                                    label = "Ulcer-free days (%)",
                                    normalValue = ng.ulcerFreeRatePercent,
                                    poorValue = pg.ulcerFreeRatePercent,
                                    maxValue = 100.0,
                                    formatValue = { String.format(Locale.US, "%.0f%%", it) }
                                )
                            }
                        }

                        // Individual ulcer longitudinal stats
                        item {
                            val us = report.ulcerStats
                            SectionCard {
                                SectionHeaderRow(title = "Individual ulcer statistics")
                                Spacer(Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    MetricStatBlock("Tracked", us.totalTrackedUlcers.toString(), "Active: ${us.activeUlcersCount}", modifier = Modifier.weight(1f))
                                    MetricStatBlock("Avg healing", us.averageHealingDays?.let { String.format(Locale.US, "%.1fd", it) } ?: "—", "${us.healedUlcersCount} healed", modifier = Modifier.weight(1f))
                                    MetricStatBlock("Ulcer-free", us.ulcerFreeDaysRecorded.toString(), "of ${us.totalDaysWithUlcerData} days", modifier = Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Max simultaneous ulcers: ${us.maxSimultaneousUlcers}" +
                                        (us.recurrencesPer30TrackedDays?.let { " · Recurrence rate: ${String.format(Locale.US, "%.1f", it)} / 30d" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Detected episodes list
                        item {
                            Text("Consecutive poor-bowel episodes (${report.episodes.size})", style = MaterialTheme.typography.titleSmall)
                        }
                        if (report.episodes.isEmpty()) {
                            item {
                                Text(
                                    "No consecutive poor-bowel episodes detected under current criteria.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(report.episodes) { ep ->
                                SectionCard(contentPadding = PaddingValues(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${ep.startDateIso} → ${ep.endDateIso}", style = MaterialTheme.typography.titleSmall)
                                        StatusPill("${ep.durationDays}d · avg ${ep.avgScore.toInt()}", sem.poor, sem.poorContainer)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "BMs: ${ep.totalBms} · No-BM days: ${ep.noBmDays} · Hard: ${ep.hardStoolCount} · Straining: ${ep.strainingEvents} · Incomplete: ${ep.incompleteEvents}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "New ulcers during: ${ep.newUlcersDuring} · Within ${report.episodeWindowDays}d after: ${ep.newUlcersAfterWindow}" +
                                            (ep.daysToFirstNewUlcer?.let { " · First after ${it}d" } ?: "") +
                                            (ep.improvedAfterRecovery?.let { if (it) " · Improved after recovery" else " · No clear drop after recovery" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ep.worsenedDuringOrAfter || ep.newUlcersDuring > 0 || ep.newUlcersAfterWindow > 0) sem.poor else sem.good
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        // Confounding factor correlations
                        item {
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Confounding factor screening",
                                    subtitle = "Spearman ρ with bowel health & ulcer severity"
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Factor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.4f))
                                    Text("ρ (Bowel)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                                    Text("ρ (Ulcer)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                                }
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                report.confounders.forEach { cf ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(cf.variableName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.4f))
                                        Text(
                                            cf.rWithBowel?.let { String.format(Locale.US, "%.2f (n=%d)", it, cf.nBowel) } ?: "— (n=${cf.nBowel})",
                                            style = MetricSmallMono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(0.8f)
                                        )
                                        Text(
                                            cf.rWithUlcerSeverity?.let { String.format(Locale.US, "%.2f (n=%d)", it, cf.nUlcer) } ?: "— (n=${cf.nUlcer})",
                                            style = MetricSmallMono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(0.8f)
                                        )
                                    }
                                }
                            }
                        }

                        // Exploratory multivariable regression
                        item {
                            val reg = report.regression
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Exploratory multivariable model",
                                    subtitle = "Standardized OLS predicting ulcer severity (anti-overfitting guarded)"
                                )
                                Spacer(Modifier.height(10.dp))
                                if (reg.skippedReason != null) {
                                    Text(reg.skippedReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    Text(
                                        String.format(Locale.US, "n = %d complete days · R² = %.2f · Adjusted R² = %.2f", reg.n, reg.rSquared, reg.adjustedRSquared),
                                        style = MetricSmallMono,
                                        color = sem.analytics
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    reg.coefficients.forEach { c ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(c.name, style = MaterialTheme.typography.bodySmall)
                                            Text(
                                                String.format(Locale.US, "β = %+.2f (%s)", c.beta, c.direction),
                                                style = MetricSmallMono,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        // Dedicated MY HYPOTHESIS testing mode
                        item {
                            SectionCard(
                                containerColor = sem.analyticsContainer.copy(alpha = 0.25f),
                                borderColor = sem.analytics.copy(alpha = 0.35f)
                            ) {
                                Text("MY HYPOTHESIS", style = MaterialTheme.typography.labelSmall, color = sem.analytics, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text("Test a specific exposure, outcome, and delay using your real logged data.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(12.dp))

                                Text("Exposure", style = MaterialTheme.typography.labelLarge)
                                ChipSelectRow(
                                    items = HypothesisExposure.entries,
                                    selected = hypothesisQuery.exposure,
                                    labelOf = { it.label },
                                    onSelect = { onUpdateHypothesis(it, hypothesisQuery.outcome, hypothesisQuery.lagDays) }
                                )

                                Spacer(Modifier.height(10.dp))
                                Text("Outcome", style = MaterialTheme.typography.labelLarge)
                                ChipSelectRow(
                                    items = HypothesisOutcome.entries,
                                    selected = hypothesisQuery.outcome,
                                    labelOf = { it.label },
                                    onSelect = { onUpdateHypothesis(hypothesisQuery.exposure, it, hypothesisQuery.lagDays) }
                                )

                                Spacer(Modifier.height(10.dp))
                                Text("Time lag", style = MaterialTheme.typography.labelLarge)
                                ChipSelectRow(
                                    items = AnalyticsEngine.STANDARD_LAGS,
                                    selected = hypothesisQuery.lagDays,
                                    labelOf = { if (it == 0) "Same day" else "$it day${if (it == 1) "" else "s"}" },
                                    onSelect = { onUpdateHypothesis(hypothesisQuery.exposure, hypothesisQuery.outcome, it) }
                                )
                            }
                        }

                        item {
                            SectionCard {
                                SectionHeaderRow(
                                    title = "Focused analysis result",
                                    subtitle = "n = ${hypothesisResult.n} paired observations"
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    hypothesisResult.plainLanguageSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(12.dp))
                                HypothesisComparisonBars(
                                    exposedAvg = hypothesisResult.exposedGroupAvg,
                                    unexposedAvg = hypothesisResult.unexposedGroupAvg,
                                    exposedCount = hypothesisResult.exposedCount,
                                    unexposedCount = hypothesisResult.unexposedCount
                                )
                                hypothesisResult.correlation?.let { corr ->
                                    Spacer(Modifier.height(12.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(Modifier.height(8.dp))
                                    CorrelationRowCard("Association statistics", corr)
                                }
                            }
                        }
                    }

                    4 -> {
                        // Automatic data-grounded insights
                        items(report.insights, key = { it.id }) { ins ->
                            val (accent, container) = when (ins.tone) {
                                InsightTone.POSITIVE -> sem.good to sem.goodContainer
                                InsightTone.CAUTION -> sem.poor to sem.poorContainer
                                InsightTone.INFO -> sem.analytics to sem.analyticsContainer
                                InsightTone.NEUTRAL -> sem.missing to MaterialTheme.colorScheme.surfaceVariant
                            }
                            SectionCard(
                                containerColor = container.copy(alpha = 0.45f),
                                borderColor = accent.copy(alpha = 0.3f)
                            ) {
                                Text(ins.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(ins.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Text(ins.observationWindow, style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                        }
                    }
                }

                item {
                    MedicalNoteStrip(
                        text = "Observational research only: correlations, lags, and group differences do NOT prove that constipation causes oral ulcers. Seek medical evaluation for persistent ulcers (> 2 weeks) or concerning GI symptoms."
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    if (showCustomRangeDialog) {
        var startTxt by remember { mutableStateOf(rangeSelection.customStartIso ?: AppDate.today().minusDays(29).toIso()) }
        var endTxt by remember { mutableStateOf(rangeSelection.customEndIso ?: AppDate.today().toIso()) }
        AlertDialog(
            onDismissRequest = { showCustomRangeDialog = false },
            title = { Text("Custom date range") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startTxt, onValueChange = { startTxt = it }, label = { Text("Start (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = endTxt, onValueChange = { endTxt = it }, label = { Text("End (YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val s = AppDate.parseOrNull(startTxt)?.toIso()
                    val e = AppDate.parseOrNull(endTxt)?.toIso()
                    if (s != null && e != null && s <= e) {
                        onSetCustomRange(s, e)
                    }
                    showCustomRangeDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showCustomRangeDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SurfaceSummaryStrip(bowelDays: Int, ulcerDays: Int, pairedDays: Int, totalDays: Int) {
    SectionCard(contentPadding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            MiniStat("Span", "${totalDays}d")
            MiniStat("Bowel days", "$bowelDays")
            MiniStat("Ulcer days", "$ulcerDays")
            MiniStat("Paired", "$pairedDays")
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MetricSmallMono, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CorrelationRowCard(title: String, corr: CorrelationResult) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("n = ${corr.n}", style = MetricSmallMono, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val pr = corr.pearsonR?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
            val ci = if (corr.pearsonCiLow != null && corr.pearsonCiHigh != null) {
                String.format(Locale.US, " [%.2f, %.2f]", corr.pearsonCiLow, corr.pearsonCiHigh)
            } else ""
            Text("Pearson r: $pr$ci", style = MetricSmallMono, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val sr = corr.spearmanRho?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
            Text("Spearman ρ: $sr", style = MetricSmallMono, color = MaterialTheme.colorScheme.primary)
            Text("${corr.strength} · ${corr.direction}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        corr.sampleWarning?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = TrackerTheme.semantic.intermediate)
        }
    }
}
