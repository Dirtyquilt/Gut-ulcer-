package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.BowelEntry
import com.example.data.model.BowelPreset
import com.example.data.model.SeverityLevel
import com.example.data.model.TimeSlot
import com.example.data.model.UlcerLocation
import com.example.data.repository.AllHealthData
import com.example.domain.BowelScorer
import com.example.ui.components.LegendDot
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.TrackerTheme
import com.example.util.AppDate

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    POOR_BOWEL("Poor bowel"),
    ULCER_ACTIVE("Ulcer active"),
    NEW_ULCER("New ulcer"),
    MISSING("Missing")
}

@Composable
fun HistoryScreen(
    selectedDateIso: String,
    allData: AllHealthData,
    poorThreshold: Int,
    onSelectDate: (String) -> Unit,
    onOpenBowelForDate: (String) -> Unit,
    onOpenUlcerForDate: (String) -> Unit,
    onOpenContextForDate: (String) -> Unit,
    onDeleteBowelEntry: (BowelEntry) -> Unit,
    onDeleteUlcerLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    val today = remember { AppDate.today() }
    var displayedMonth by remember { mutableStateOf(AppDate(today.year, today.month, 1)) }
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }

    val bowelByDate = remember(allData.bowelEntries) { allData.bowelEntries.groupBy { it.dateIso } }
    val ulcerLogByDate = remember(allData.dailyUlcerLogs) { allData.dailyUlcerLogs.associateBy { it.dateIso } }
    val ctxByDate = remember(allData.contexts) { allData.contexts.associateBy { it.dateIso } }
    val newUlcerDates = remember(allData.ulcers) { allData.ulcers.map { it.appearedDateIso }.toSet() }
    val healedUlcerDates = remember(allData.ulcers) { allData.ulcers.mapNotNull { it.healedDateIso }.toSet() }

    val selectedBowelEntries = bowelByDate[selectedDateIso].orEmpty().sortedBy { it.timestampMillis }
    val selectedCtx = ctxByDate[selectedDateIso]
    val selectedBowelSummary = BowelScorer.summarizeDay(selectedDateIso, selectedBowelEntries, selectedCtx?.eveningBowelSummary)
    val selectedUlcerLog = ulcerLogByDate[selectedDateIso]
    val selectedNewUlcers = allData.ulcers.filter { it.appearedDateIso == selectedDateIso }
    val selectedHealedUlcers = allData.ulcers.filter { it.healedDateIso == selectedDateIso }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Calendar & History", style = MaterialTheme.typography.headlineMedium)
            }

            // Filter chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Scrollable-feel compact row of 5 filters across 2 lines if needed
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(HistoryFilter.ALL, HistoryFilter.POOR_BOWEL, HistoryFilter.ULCER_ACTIVE).forEach { f ->
                                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(HistoryFilter.NEW_ULCER, HistoryFilter.MISSING).forEach { f ->
                                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                    }
                }
            }

            // Monthly calendar card
            item {
                SectionCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { displayedMonth = displayedMonth.plusMonths(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(displayedMonth.monthYearLabel(), style = MaterialTheme.typography.titleMedium)
                        IconButton(
                            onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                            enabled = displayedMonth.year < today.year || (displayedMonth.year == today.year && displayedMonth.month < today.month)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                            Text(
                                d,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    val leadingBlanks = displayedMonth.dayOfWeek() - 1
                    val daysInMonth = displayedMonth.daysInMonth()
                    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (row in 0 until totalCells / 7) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (col in 0 until 7) {
                                    val cellIdx = row * 7 + col
                                    val dayNum = cellIdx - leadingBlanks + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val date = AppDate(displayedMonth.year, displayedMonth.month, dayNum)
                                        val iso = date.toIso()
                                        val bSum = BowelScorer.summarizeDay(iso, bowelByDate[iso].orEmpty(), ctxByDate[iso]?.eveningBowelSummary)
                                        val uLog = ulcerLogByDate[iso]
                                        val hasNew = iso in newUlcerDates
                                        val hasHealed = iso in healedUlcerDates
                                        val isMissing = !bSum.hasExplicitData && uLog == null && date <= today

                                        val dimmed = when (filter) {
                                            HistoryFilter.ALL -> false
                                            HistoryFilter.POOR_BOWEL -> (bSum.healthScore ?: 100) >= poorThreshold
                                            HistoryFilter.ULCER_ACTIVE -> (uLog?.activeUlcerCount ?: 0) == 0
                                            HistoryFilter.NEW_ULCER -> !hasNew
                                            HistoryFilter.MISSING -> !isMissing
                                        }

                                        CalendarDayCell(
                                            dayNum = dayNum,
                                            isSelected = iso == selectedDateIso,
                                            isToday = date == today,
                                            bowelColor = bSum.healthScore?.let { sem.forBowelScore(it) },
                                            ulcerColor = uLog?.let { if (it.activeUlcerCount == 0) sem.good else sem.forUlcerSeverity(it.overallSeverity) },
                                            hasNewUlcer = hasNew,
                                            hasHealedUlcer = hasHealed,
                                            isMissing = isMissing,
                                            dimmed = dimmed,
                                            onClick = { onSelectDate(iso) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LegendDot("Good", sem.good)
                        LegendDot("Mixed", sem.intermediate)
                        LegendDot("Poor/Ulcer", sem.poor)
                        LegendDot("+=New ✓=Healed", sem.analytics)
                    }
                }
            }

            // Selected date complete record
            item {
                val dateLabel = AppDate.parseOrToday(selectedDateIso).fullLabel()
                SectionCard {
                    SectionHeaderRow(
                        title = dateLabel,
                        subtitle = if (!selectedBowelSummary.hasExplicitData && selectedUlcerLog == null && selectedCtx == null) {
                            "Missing day — no entries logged (not treated as zero)"
                        } else "Complete daily record"
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onOpenBowelForDate(selectedDateIso) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Bowel", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { onOpenUlcerForDate(selectedDateIso) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Ulcer", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { onOpenContextForDate(selectedDateIso) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Context", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    // Bowel section
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Bowel score: ${selectedBowelSummary.healthScore?.toString() ?: "Missing"} · BMs: ${if (selectedBowelSummary.hasExplicitData) selectedBowelSummary.totalBms else "—"}",
                        style = MaterialTheme.typography.titleSmall,
                        color = sem.forBowelScore(selectedBowelSummary.healthScore)
                    )
                    selectedBowelEntries.forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${TimeSlot.fromKey(b.timeSlot).label} · ${BowelPreset.fromKey(b.preset).shortLabel}" +
                                    (b.bristolType?.let { " · Bristol $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { onDeleteBowelEntry(b) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete bowel entry", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Ulcer section
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (selectedUlcerLog == null) "Ulcer status: Missing"
                            else "Ulcers: ${selectedUlcerLog.activeUlcerCount} · ${SeverityLevel.fromKey(selectedUlcerLog.overallSeverity).label} · Pain ${selectedUlcerLog.overallPain}/10",
                            style = MaterialTheme.typography.titleSmall,
                            color = selectedUlcerLog?.let { sem.forUlcerSeverity(it.overallSeverity) } ?: sem.missing,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedUlcerLog != null) {
                            IconButton(onClick = { onDeleteUlcerLog(selectedDateIso) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete daily ulcer log", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    selectedNewUlcers.forEach { u ->
                        Text("• New: ${u.code} (${UlcerLocation.fromKey(u.location).label})", style = MaterialTheme.typography.bodySmall, color = sem.poor)
                    }
                    selectedHealedUlcers.forEach { u ->
                        Text("• Healed: ${u.code} (${UlcerLocation.fromKey(u.location).label})", style = MaterialTheme.typography.bodySmall, color = sem.good)
                    }

                    // Context section
                    selectedCtx?.let { c ->
                        val itemsList = buildList {
                            c.waterLitres?.let { add("Water ${it}L") }
                            c.dietaryFibre?.let { add("Fibre $it") }
                            c.sleepHours?.let { add("Sleep ${it}h") }
                            c.stress?.let { add("Stress $it/10") }
                            if (c.spicyOrAcidicFood == true) add("Spicy food")
                            if (c.feverOrIllness == true) add("Illness/fever")
                            c.eveningUnusualEvent?.let { if (it != "NOTHING") add("Event: $it") }
                        }
                        if (itemsList.isNotEmpty() || !c.notes.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(8.dp))
                            Text("Context", style = MaterialTheme.typography.titleSmall)
                            if (itemsList.isNotEmpty()) {
                                Text(itemsList.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            c.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNum: Int,
    isSelected: Boolean,
    isToday: Boolean,
    bowelColor: Color?,
    ulcerColor: Color?,
    hasNewUlcer: Boolean,
    hasHealedUlcer: Boolean,
    isMissing: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dimmed) 0.12f else 0.35f)
    }
    val border = when {
        isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isToday -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        else -> null
    }
    Surface(
        modifier = modifier
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("calendar_day_$dayNum"),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = dayNum.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dimmed) 0.3f else 1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (bowelColor != null) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(bowelColor.copy(alpha = if (dimmed) 0.25f else 1f)))
                }
                if (ulcerColor != null) {
                    Box(Modifier.size(6.dp).clip(RoundedCornerShape(2.dp)).background(ulcerColor.copy(alpha = if (dimmed) 0.25f else 1f)))
                }
                if (isMissing && bowelColor == null && ulcerColor == null) {
                    Box(Modifier.size(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = if (dimmed) 0.2f else 0.45f)))
                }
            }
            if (hasNewUlcer || hasHealedUlcer) {
                Text(
                    text = (if (hasNewUlcer) "+" else "") + (if (hasHealedUlcer) "✓" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasNewUlcer) TrackerTheme.semantic.poor else TrackerTheme.semantic.good
                )
            } else {
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
