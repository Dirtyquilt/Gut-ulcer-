package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SeverityLevel
import com.example.data.repository.AllHealthData
import com.example.domain.BowelScorer
import com.example.domain.FullAnalyticsReport
import com.example.ui.components.CompactSevenDayChart
import com.example.ui.components.MedicalNoteStrip
import com.example.ui.components.MetricStatBlock
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.TrackerTheme
import com.example.util.AppDate

@Composable
fun DashboardScreen(
    allData: AllHealthData,
    report7d: FullAnalyticsReport,
    onLogBowelClick: () -> Unit,
    onLogUlcerClick: () -> Unit,
    onAddNewUlcerClick: () -> Unit,
    onEveningCheckInClick: () -> Unit,
    onOpenContextClick: () -> Unit,
    onOpenAnalyticsClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    val today = AppDate.today()
    val todayIso = today.toIso()
    val todayBowelEntries = allData.bowelEntries.filter { it.dateIso == todayIso }
    val todayContext = allData.contexts.firstOrNull { it.dateIso == todayIso }
    val todayBowelSummary = BowelScorer.summarizeDay(todayIso, todayBowelEntries, todayContext?.eveningBowelSummary)
    val todayUlcerLog = allData.dailyUlcerLogs.firstOrNull { it.dateIso == todayIso }
    val activeUlcers = allData.ulcers.filter { it.isActive }
    val lastBmTime = allData.bowelEntries.filter { !it.isNoBm }.maxByOrNull { it.timestampMillis }?.let { entry ->
        val d = AppDate.parseOrNull(entry.dateIso)
        val dayPrefix = when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> d?.shortLabel() ?: entry.dateIso
        }
        "$dayPrefix, ${AppDate.formatTime(entry.timestampMillis)}"
    } ?: "None logged"

    val hasAnyData = allData.bowelEntries.isNotEmpty() || allData.dailyUlcerLogs.isNotEmpty() || allData.ulcers.isNotEmpty()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimal header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Gut & Ulcer",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${today.weekdayShort()}, ${today.fullLabel()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettingsClick,
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings, export, and backup"
                        )
                    }
                }
            }

            // Two prominent primary actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onLogBowelClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("dashboard_log_bowel_button"),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = sem.trackingBlue,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_log_bowel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = onLogUlcerClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("dashboard_log_ulcer_button"),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = sem.analytics,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_log_ulcer),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onAddNewUlcerClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_add_ulcer_button"),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Outlined.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New ulcer", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onEveningCheckInClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_checkin_button"),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Outlined.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check-in", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onOpenContextClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_context_button"),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Outlined.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Context", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Today's summary card
            item {
                SectionCard {
                    SectionHeaderRow(
                        title = "Today's summary",
                        trailing = {
                            val score = todayBowelSummary.healthScore
                            StatusPill(
                                label = when {
                                    score == null -> "Not logged"
                                    score >= 70 -> "Good"
                                    score >= 45 -> "Mixed"
                                    else -> "Poor"
                                },
                                color = sem.forBowelScore(score),
                                containerColor = if (score == null) MaterialTheme.colorScheme.surfaceVariant
                                else sem.containerForBowelScore(score)
                            )
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MetricStatBlock(
                            label = "Bowel score",
                            value = todayBowelSummary.healthScore?.toString() ?: "—",
                            subtitle = if (todayBowelSummary.noBmRecorded) "Explicit no BM" else "${todayBowelSummary.totalBms} BM(s) today",
                            accentColor = sem.forBowelScore(todayBowelSummary.healthScore),
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatBlock(
                            label = "Active ulcers",
                            value = when {
                                todayUlcerLog != null -> if (todayUlcerLog.activeUlcerCount >= 4) "4+" else todayUlcerLog.activeUlcerCount.toString()
                                activeUlcers.isNotEmpty() -> activeUlcers.size.toString()
                                else -> "—"
                            },
                            subtitle = todayUlcerLog?.let { SeverityLevel.fromKey(it.overallSeverity).label } ?: "Not logged today",
                            accentColor = todayUlcerLog?.let { sem.forUlcerSeverity(it.overallSeverity) } ?: sem.missing,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatBlock(
                            label = "Pain (0–10)",
                            value = todayUlcerLog?.overallPain?.toString() ?: "—",
                            subtitle = if (activeUlcers.isNotEmpty()) "${activeUlcers.size} tracked" else "No active",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Last BM: $lastBmTime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (activeUlcers.isNotEmpty()) {
                            Text(
                                text = "Episode: ${report7d.currentUlcerEpisodeDays}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = sem.poor
                            )
                        }
                    }
                }
            }

            // Current streaks / episodes strip (only shown if active)
            if (report7d.currentConsecutivePoorDays >= 1 || report7d.currentUlcerEpisodeDays >= 1) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (report7d.currentConsecutivePoorDays >= 1) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = sem.poorContainer.copy(alpha = 0.7f)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("Low bowel streak", style = MaterialTheme.typography.labelSmall, color = sem.poor)
                                    Text(
                                        "${report7d.currentConsecutivePoorDays} day${if (report7d.currentConsecutivePoorDays == 1) "" else "s"}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = sem.poor
                                    )
                                }
                            }
                        }
                        if (report7d.currentUlcerEpisodeDays >= 1) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = sem.intermediateContainer.copy(alpha = 0.7f)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("Current ulcer episode", style = MaterialTheme.typography.labelSmall, color = sem.intermediate)
                                    Text(
                                        "${report7d.currentUlcerEpisodeDays} day${if (report7d.currentUlcerEpisodeDays == 1) "" else "s"}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = sem.intermediate
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7-day overview graph
            item {
                SectionCard {
                    SectionHeaderRow(
                        title = "Seven-day overview",
                        subtitle = "Gaps indicate unlogged days",
                        trailing = {
                            TextButton(onClick = onOpenAnalyticsClick) {
                                Icon(Icons.Outlined.Insights, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Analyze")
                            }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    if (!hasAnyData) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Outlined.Healing,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Your 7-day chart appears after your first log.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "All data stays private on this device.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    } else {
                        CompactSevenDayChart(snapshots = report7d.timeline)
                    }
                }
            }

            // Automatic observation card
            item {
                val primaryInsight = report7d.insights.firstOrNull()
                if (primaryInsight != null) {
                    SectionCard(
                        containerColor = sem.analyticsContainer.copy(alpha = 0.45f),
                        borderColor = sem.analytics.copy(alpha = 0.25f)
                    ) {
                        Text(
                            text = "OBSERVATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.analytics,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = primaryInsight.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = primaryInsight.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Safety note
            item {
                MedicalNoteStrip(text = stringResource(R.string.medical_disclaimer_short))
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
