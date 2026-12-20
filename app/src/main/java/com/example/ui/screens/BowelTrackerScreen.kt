package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BowelEntry
import com.example.data.model.BowelPreset
import com.example.data.model.BristolType
import com.example.data.model.SatisfactionLevel
import com.example.data.model.StoolQuantity
import com.example.data.model.StrainingLevel
import com.example.data.model.TimeSlot
import com.example.data.repository.AllHealthData
import com.example.domain.BowelScorer
import com.example.ui.components.ChipSelectRow
import com.example.ui.components.DateNavigatorBar
import com.example.ui.components.MetricStatBlock
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.TrackerTheme
import com.example.util.AppDate
import kotlin.math.roundToInt

@Composable
fun BowelTrackerScreen(
    selectedDateIso: String,
    allData: AllHealthData,
    onDateSelected: (String) -> Unit,
    onQuickLog: (
        dateIso: String,
        timeSlot: String,
        preset: BowelPreset,
        quantity: String?,
        bristolType: Int?,
        satisfaction: Int?,
        straining: String?,
        incompleteEvacuation: Boolean?,
        bloating: Int?,
        abdominalDiscomfort: Int?,
        painDuringDefecation: Boolean?,
        notes: String?
    ) -> Unit,
    onUpdateEntry: (BowelEntry) -> Unit,
    onDeleteEntry: (BowelEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    var selectedSlot by remember { mutableStateOf(TimeSlot.fromKey(AppDate.currentTimeSlot())) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showScoreInfo by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<BowelEntry?>(null) }

    // Optional advanced draft values (never silently assume straining on hard stools)
    var advPreset by remember { mutableStateOf(BowelPreset.NORMAL) }
    var advQuantity by remember { mutableStateOf<StoolQuantity?>(StoolQuantity.MODERATE) }
    var advBristol by remember { mutableStateOf<BristolType?>(BristolType.TYPE_4) }
    var advSatisfaction by remember { mutableStateOf<SatisfactionLevel?>(SatisfactionLevel.SAT) }
    var advStraining by remember { mutableStateOf<StrainingLevel?>(null) }
    var advIncomplete by remember { mutableStateOf<Boolean?>(null) }
    var advBloating by remember { mutableFloatStateOf(0f) }
    var advDiscomfort by remember { mutableFloatStateOf(0f) }
    var advPainDef by remember { mutableStateOf(false) }
    var advNotes by remember { mutableStateOf("") }

    val dayEntries = remember(allData.bowelEntries, selectedDateIso) {
        allData.bowelEntries.filter { it.dateIso == selectedDateIso }.sortedBy { it.timestampMillis }
    }
    val dayContext = remember(allData.contexts, selectedDateIso) {
        allData.contexts.firstOrNull { it.dateIso == selectedDateIso }
    }
    val summary = remember(dayEntries, dayContext, selectedDateIso) {
        BowelScorer.summarizeDay(selectedDateIso, dayEntries, dayContext?.eveningBowelSummary)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bowel Tracker", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = { showScoreInfo = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "Scoring methodology")
                    }
                }
            }

            item {
                DateNavigatorBar(selectedDateIso = selectedDateIso, onDateSelected = onDateSelected)
            }

            // Time slot selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Time slot", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        TimeSlot.entries.forEachIndexed { idx, slot ->
                            SegmentedButton(
                                selected = selectedSlot == slot,
                                onClick = { selectedSlot = slot },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = TimeSlot.entries.size),
                                modifier = Modifier.testTag("bowel_slot_${slot.key.lowercase()}")
                            ) {
                                Text(slot.label, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // One-tap presets (auto-save immediately!)
            item {
                SectionCard {
                    SectionHeaderRow(
                        title = "One-tap quick log",
                        subtitle = "Saves immediately to ${selectedSlot.label.lowercase()} — edit anytime"
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PresetActionRow(
                            preset = BowelPreset.NORMAL,
                            accent = sem.good,
                            container = sem.goodContainer,
                            icon = Icons.Outlined.CheckCircle,
                            onClick = {
                                onQuickLog(
                                    selectedDateIso, selectedSlot.key, BowelPreset.NORMAL,
                                    BowelPreset.NORMAL.defaultQuantity, BowelPreset.NORMAL.defaultBristol,
                                    BowelPreset.NORMAL.defaultSatisfaction, BowelPreset.NORMAL.defaultStraining,
                                    BowelPreset.NORMAL.defaultIncomplete, null, null, null, null
                                )
                            }
                        )
                        PresetActionRow(
                            preset = BowelPreset.SMALL_INCOMPLETE,
                            accent = sem.intermediate,
                            container = sem.intermediateContainer,
                            icon = Icons.Outlined.WarningAmber,
                            onClick = {
                                onQuickLog(
                                    selectedDateIso, selectedSlot.key, BowelPreset.SMALL_INCOMPLETE,
                                    BowelPreset.SMALL_INCOMPLETE.defaultQuantity, BowelPreset.SMALL_INCOMPLETE.defaultBristol,
                                    BowelPreset.SMALL_INCOMPLETE.defaultSatisfaction, null,
                                    true, null, null, null, null
                                )
                            }
                        )
                        PresetActionRow(
                            preset = BowelPreset.HARD_DIFFICULT,
                            accent = sem.poor,
                            container = sem.poorContainer,
                            icon = Icons.Outlined.ReportProblem,
                            onClick = {
                                onQuickLog(
                                    selectedDateIso, selectedSlot.key, BowelPreset.HARD_DIFFICULT,
                                    BowelPreset.HARD_DIFFICULT.defaultQuantity, BowelPreset.HARD_DIFFICULT.defaultBristol,
                                    BowelPreset.HARD_DIFFICULT.defaultSatisfaction, null,
                                    null, null, null, null, null
                                )
                            }
                        )
                        PresetActionRow(
                            preset = BowelPreset.SOFT_LOOSE,
                            accent = sem.trackingBlue,
                            container = sem.trackingBlueContainer,
                            icon = Icons.Outlined.WaterDrop,
                            onClick = {
                                onQuickLog(
                                    selectedDateIso, selectedSlot.key, BowelPreset.SOFT_LOOSE,
                                    BowelPreset.SOFT_LOOSE.defaultQuantity, BowelPreset.SOFT_LOOSE.defaultBristol,
                                    BowelPreset.SOFT_LOOSE.defaultSatisfaction, "NONE",
                                    false, null, null, null, null
                                )
                            }
                        )
                        PresetActionRow(
                            preset = BowelPreset.NO_BM,
                            accent = sem.missing,
                            container = MaterialTheme.colorScheme.surfaceVariant,
                            icon = Icons.Outlined.RemoveCircleOutline,
                            onClick = {
                                onQuickLog(
                                    selectedDateIso, selectedSlot.key, BowelPreset.NO_BM,
                                    null, null, null, null, null, null, null, null, null
                                )
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { showAdvanced = !showAdvanced },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bowel_more_details_button")
                    ) {
                        Icon(
                            if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (showAdvanced) "Hide detailed entry" else "More details (Bristol scale, symptoms)")
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text("Preset category", style = MaterialTheme.typography.labelLarge)
                            ChipSelectRow(
                                items = BowelPreset.entries.filter { !it.isNoBm },
                                selected = advPreset,
                                labelOf = { it.shortLabel },
                                onSelect = {
                                    advPreset = it
                                    advQuantity = StoolQuantity.fromKey(it.defaultQuantity)
                                    advBristol = BristolType.fromInt(it.defaultBristol)
                                    advSatisfaction = SatisfactionLevel.fromInt(it.defaultSatisfaction)
                                    advStraining = StrainingLevel.fromKey(it.defaultStraining)
                                    advIncomplete = it.defaultIncomplete
                                }
                            )

                            Text("Quantity", style = MaterialTheme.typography.labelLarge)
                            ChipSelectRow(
                                items = StoolQuantity.entries,
                                selected = advQuantity,
                                labelOf = { it.label },
                                onSelect = { advQuantity = it }
                            )

                            Text("Bristol Stool Form Scale (1–7)", style = MaterialTheme.typography.labelLarge)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                BristolType.entries.forEach { bt ->
                                    val sel = advBristol == bt
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable { advBristol = bt },
                                        shape = MaterialTheme.shapes.small,
                                        color = if (sel) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = if (sel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when (bt.type) {
                                                            1, 2 -> sem.poorContainer
                                                            3, 4 -> sem.goodContainer
                                                            5 -> sem.intermediateContainer
                                                            else -> sem.trackingBlueContainer
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "${bt.type}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = when (bt.type) {
                                                        1, 2 -> sem.poor
                                                        3, 4 -> sem.good
                                                        5 -> sem.intermediate
                                                        else -> sem.trackingBlue
                                                    }
                                                )
                                            }
                                            Column {
                                                Text(bt.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                                Text(bt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }

                            Text("Satisfaction", style = MaterialTheme.typography.labelLarge)
                            ChipSelectRow(
                                items = SatisfactionLevel.entries,
                                selected = advSatisfaction,
                                labelOf = { it.label },
                                onSelect = { advSatisfaction = it }
                            )

                            Text("Straining (optional)", style = MaterialTheme.typography.labelLarge)
                            ChipSelectRow(
                                items = StrainingLevel.entries,
                                selected = advStraining,
                                labelOf = { it.label },
                                onSelect = { advStraining = if (advStraining == it) null else it }
                            )

                            Text("Incomplete evacuation", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = advIncomplete == true,
                                    onClick = { advIncomplete = true },
                                    label = { Text("Yes") }
                                )
                                FilterChip(
                                    selected = advIncomplete == false,
                                    onClick = { advIncomplete = false },
                                    label = { Text("No") }
                                )
                                FilterChip(
                                    selected = advIncomplete == null,
                                    onClick = { advIncomplete = null },
                                    label = { Text("Unsure") }
                                )
                            }

                            Text("Bloating: ${advBloating.roundToInt()}/10", style = MaterialTheme.typography.labelLarge)
                            Slider(value = advBloating, onValueChange = { advBloating = it }, valueRange = 0f..10f, steps = 9)

                            Text("Abdominal discomfort: ${advDiscomfort.roundToInt()}/10", style = MaterialTheme.typography.labelLarge)
                            Slider(value = advDiscomfort, onValueChange = { advDiscomfort = it }, valueRange = 0f..10f, steps = 9)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Pain during defecation", style = MaterialTheme.typography.labelLarge)
                                Switch(checked = advPainDef, onCheckedChange = { advPainDef = it })
                            }

                            OutlinedTextField(
                                value = advNotes,
                                onValueChange = { advNotes = it },
                                label = { Text("Optional notes") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3
                            )

                            Button(
                                onClick = {
                                    onQuickLog(
                                        selectedDateIso,
                                        selectedSlot.key,
                                        advPreset,
                                        advQuantity?.key,
                                        advBristol?.type,
                                        advSatisfaction?.value,
                                        advStraining?.key,
                                        advIncomplete,
                                        advBloating.roundToInt().takeIf { it > 0 },
                                        advDiscomfort.roundToInt().takeIf { it > 0 },
                                        advPainDef,
                                        advNotes
                                    )
                                    advNotes = ""
                                    advBloating = 0f
                                    advDiscomfort = 0f
                                    advPainDef = false
                                    showAdvanced = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("bowel_save_detailed_button")
                            ) {
                                Text("Save detailed bowel entry")
                            }
                        }
                    }
                }
            }

            // Automatic daily bowel summary
            item {
                SectionCard {
                    SectionHeaderRow(
                        title = "Daily bowel summary",
                        subtitle = if (!summary.hasExplicitData) "No records for this date (missing)" else "Calculated automatically"
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MetricStatBlock(
                            label = "Health score",
                            value = summary.healthScore?.toString() ?: "—",
                            accentColor = sem.forBowelScore(summary.healthScore),
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatBlock(
                            label = "Total BMs",
                            value = if (!summary.hasExplicitData) "—" else summary.totalBms.toString(),
                            subtitle = if (summary.noBmRecorded) "No BM logged" else null,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatBlock(
                            label = "Satisfactory",
                            value = if (!summary.hasExplicitData) "—" else summary.satisfactoryCount.toString(),
                            subtitle = "Unsat: ${summary.unsatisfactoryCount}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (summary.hasExplicitData && !summary.isFromEveningFallback) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Hard: ${summary.hardStoolCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Soft/loose: ${summary.softOrLooseCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Straining: ${summary.strainingCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Incomplete: ${summary.incompleteEvacuationCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Logged entries for this day
            item {
                Text(
                    "Entries on ${AppDate.parseOrToday(selectedDateIso).shortLabel()} (${dayEntries.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (dayEntries.isEmpty()) {
                item {
                    Text(
                        "No entries recorded yet for this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(dayEntries, key = { it.id }) { entry ->
                    val preset = BowelPreset.fromKey(entry.preset)
                    val score = BowelScorer.scoreSingleEntry(entry).roundToInt()
                    SectionCard(contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(preset.shortLabel, style = MaterialTheme.typography.titleSmall)
                                    StatusPill(
                                        label = "${TimeSlot.fromKey(entry.timeSlot).label} · ${AppDate.formatTime(entry.timestampMillis)}",
                                        color = sem.forBowelScore(score),
                                        containerColor = sem.containerForBowelScore(score)
                                    )
                                }
                                val detailParts = buildList {
                                    entry.bristolType?.let { add("Bristol $it") }
                                    entry.quantity?.let { StoolQuantity.fromKey(it)?.label?.let(this::add) }
                                    entry.satisfaction?.let { SatisfactionLevel.fromInt(it)?.shortLabel?.let { s -> add("Sat: $s") } }
                                    entry.straining?.let { if (it != "NONE") add("Straining: ${it.lowercase()}") }
                                    if (entry.incompleteEvacuation == true) add("Incomplete")
                                    if (entry.painDuringDefecation == true) add("Painful")
                                }
                                if (detailParts.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        detailParts.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!entry.notes.isNullOrBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row {
                                IconButton(onClick = { editingEntry = entry }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit bowel entry", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteEntry(entry) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete bowel entry", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showScoreInfo) {
        AlertDialog(
            onDismissRequest = { showScoreInfo = false },
            title = { Text("Bowel Health Score (0–100)") },
            text = { Text(BowelScorer.SCORING_EXPLANATION, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { showScoreInfo = false }) { Text("Got it") } }
        )
    }

    editingEntry?.let { entry ->
        EditBowelEntryDialog(
            entry = entry,
            onDismiss = { editingEntry = null },
            onSave = { updated ->
                onUpdateEntry(updated)
                editingEntry = null
            }
        )
    }
}

@Composable
private fun PresetActionRow(
    preset: BowelPreset,
    accent: Color,
    container: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("bowel_preset_${preset.key.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        color = container.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(preset.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                val hint = when (preset) {
                    BowelPreset.NORMAL -> "Bristol 4 · Moderate · Satisfactory"
                    BowelPreset.SMALL_INCOMPLETE -> "Bristol 3 · Little · Incomplete"
                    BowelPreset.HARD_DIFFICULT -> "Bristol 2 · Little · Straining unspecified"
                    BowelPreset.SOFT_LOOSE -> "Bristol 6 · Moderate · Soft/loose"
                    BowelPreset.NO_BM -> "Logs an explicit zero-BM record"
                }
                Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Tap", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EditBowelEntryDialog(
    entry: BowelEntry,
    onDismiss: () -> Unit,
    onSave: (BowelEntry) -> Unit
) {
    var slot by remember { mutableStateOf(TimeSlot.fromKey(entry.timeSlot)) }
    var preset by remember { mutableStateOf(BowelPreset.fromKey(entry.preset)) }
    var bristol by remember { mutableStateOf(BristolType.fromInt(entry.bristolType)) }
    var sat by remember { mutableStateOf(SatisfactionLevel.fromInt(entry.satisfaction)) }
    var straining by remember { mutableStateOf(StrainingLevel.fromKey(entry.straining)) }
    var incomplete by remember { mutableStateOf(entry.incompleteEvacuation) }
    var notes by remember { mutableStateOf(entry.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit entry (${entry.dateIso})") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("Time slot", style = MaterialTheme.typography.labelMedium)
                    ChipSelectRow(TimeSlot.entries, slot, { it.label }, { slot = it })
                }
                item {
                    Text("Preset", style = MaterialTheme.typography.labelMedium)
                    ChipSelectRow(BowelPreset.entries, preset, { it.shortLabel }, { preset = it })
                }
                if (!preset.isNoBm) {
                    item {
                        Text("Bristol type", style = MaterialTheme.typography.labelMedium)
                        ChipSelectRow(BristolType.entries, bristol, { "Type ${it.type}" }, { bristol = it })
                    }
                    item {
                        Text("Satisfaction", style = MaterialTheme.typography.labelMedium)
                        ChipSelectRow(SatisfactionLevel.entries, sat, { it.shortLabel }, { sat = it })
                    }
                    item {
                        Text("Straining", style = MaterialTheme.typography.labelMedium)
                        ChipSelectRow(StrainingLevel.entries, straining, { it.label }, { straining = it })
                    }
                    item {
                        Text("Incomplete evacuation", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = incomplete == true, onClick = { incomplete = true }, label = { Text("Yes") })
                            FilterChip(selected = incomplete == false, onClick = { incomplete = false }, label = { Text("No") })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    entry.copy(
                        timeSlot = slot.key,
                        preset = preset.key,
                        isNoBm = preset.isNoBm,
                        bristolType = if (preset.isNoBm) null else bristol?.type,
                        satisfaction = if (preset.isNoBm) null else sat?.value,
                        straining = if (preset.isNoBm) null else straining?.key,
                        incompleteEvacuation = if (preset.isNoBm) null else incomplete,
                        notes = notes.takeIf { it.isNotBlank() }
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
