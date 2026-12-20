package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.local.DailyUlcerLog
import com.example.data.local.UlcerEntity
import com.example.data.local.UlcerFollowUp
import com.example.data.local.UlcerPhoto
import com.example.data.model.SeverityLevel
import com.example.data.model.UlcerChange
import com.example.data.model.UlcerFollowUpStatus
import com.example.data.model.UlcerLocation
import com.example.data.repository.AllHealthData
import com.example.ui.components.ChipSelectRow
import com.example.ui.components.DateNavigatorBar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MedicalNoteStrip
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.TrackerTheme
import com.example.util.AppDate
import java.io.File
import kotlin.math.roundToInt

@Composable
fun UlcerTrackerScreen(
    selectedDateIso: String,
    allData: AllHealthData,
    onDateSelected: (String) -> Unit,
    onSaveDailyLog: (DailyUlcerLog) -> Unit,
    onAddNewUlcer: (
        location: String,
        appearedDateIso: String,
        diameterMm: Double?,
        initialPain: Int,
        initialSeverity: String,
        description: String?,
        photoUri: Uri?
    ) -> Unit,
    onFollowUp: (ulcerId: Long, dateIso: String, status: UlcerFollowUpStatus, pain: Int?, diameterMm: Double?, notes: String?) -> Unit,
    onReopenUlcer: (Long) -> Unit,
    onDeleteUlcer: (UlcerEntity) -> Unit,
    onAddPhoto: (ulcerId: Long, dateIso: String, uri: Uri, caption: String?) -> Unit,
    onDeletePhoto: (UlcerPhoto) -> Unit,
    openAddDialogImmediately: Boolean = false,
    onConsumedOpenAddDialog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sem = TrackerTheme.semantic
    val existingLog = remember(allData.dailyUlcerLogs, selectedDateIso) {
        allData.dailyUlcerLogs.firstOrNull { it.dateIso == selectedDateIso }
    }
    val activeUlcers = remember(allData.ulcers) { allData.ulcers.filter { it.isActive } }
    val healedUlcers = remember(allData.ulcers) { allData.ulcers.filter { !it.isActive } }

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedUlcerDetail by remember { mutableStateOf<UlcerEntity?>(null) }
    var showHealedSection by remember { mutableStateOf(false) }

    LaunchedEffect(openAddDialogImmediately) {
        if (openAddDialogImmediately) {
            showAddDialog = true
            onConsumedOpenAddDialog()
        }
    }

    // Daily assessment form state (resets cleanly on date change — never copies yesterday silently)
    var ulcerCount by remember(selectedDateIso, existingLog) { mutableIntStateOf(existingLog?.activeUlcerCount ?: 0) }
    var painSlider by remember(selectedDateIso, existingLog) { mutableFloatStateOf((existingLog?.overallPain ?: 0).toFloat()) }
    var severity by remember(selectedDateIso, existingLog) { mutableStateOf(SeverityLevel.fromKey(existingLog?.overallSeverity)) }
    var change by remember(selectedDateIso, existingLog) {
        mutableStateOf(
            if (existingLog != null) UlcerChange.fromKey(existingLog.changeFromYesterday)
            else UlcerChange.SAME
        )
    }
    var eatingDiff by remember(selectedDateIso, existingLog) { mutableStateOf(SeverityLevel.fromKey(existingLog?.eatingDifficulty)) }
    var speakingDiff by remember(selectedDateIso, existingLog) { mutableStateOf(SeverityLevel.fromKey(existingLog?.speakingDifficulty)) }
    var notes by remember(selectedDateIso, existingLog) { mutableStateOf(existingLog?.notes ?: "") }
    var showFunctionalDetails by remember { mutableStateOf(false) }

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
                    Text("Oral Ulcer Tracker", style = MaterialTheme.typography.headlineMedium)
                    Button(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ulcer_add_new_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New ulcer")
                    }
                }
            }

            item { DateNavigatorBar(selectedDateIso = selectedDateIso, onDateSelected = onDateSelected) }

            // One-tap zero entry
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            ulcerCount = 0
                            painSlider = 0f
                            severity = SeverityLevel.NONE
                            change = UlcerChange.NO_ULCERS
                            eatingDiff = SeverityLevel.NONE
                            speakingDiff = SeverityLevel.NONE
                            onSaveDailyLog(
                                DailyUlcerLog(
                                    dateIso = selectedDateIso,
                                    timestampMillis = System.currentTimeMillis(),
                                    activeUlcerCount = 0,
                                    exactCountKnown = true,
                                    overallPain = 0,
                                    overallSeverity = SeverityLevel.NONE.key,
                                    changeFromYesterday = UlcerChange.NO_ULCERS.key,
                                    eatingDifficulty = SeverityLevel.NONE.key,
                                    speakingDifficulty = SeverityLevel.NONE.key,
                                    notes = notes.takeIf { it.isNotBlank() }
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ulcer_zero_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = sem.good)
                        Spacer(Modifier.width(6.dp))
                        Text("No oral ulcers", maxLines = 1)
                    }
                    if (activeUlcers.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                activeUlcers.forEach { u ->
                                    onFollowUp(u.id, selectedDateIso, UlcerFollowUpStatus.SAME, null, null, null)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ulcer_all_unchanged_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("All unchanged", maxLines = 1)
                        }
                    }
                }
            }

            // Quick daily assessment
            item {
                SectionCard {
                    SectionHeaderRow(
                        title = "Quick daily assessment",
                        subtitle = if (existingLog != null) "Logged for ${AppDate.parseOrToday(selectedDateIso).shortLabel()}" else "Not logged yet for this date",
                        trailing = if (existingLog != null) {
                            {
                                StatusPill(
                                    label = SeverityLevel.fromKey(existingLog.overallSeverity).label,
                                    color = sem.forUlcerSeverity(existingLog.overallSeverity),
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        } else null
                    )
                    Spacer(Modifier.height(12.dp))

                    Text("Active ulcer count", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "0", 1 to "1", 2 to "2", 3 to "3", 4 to "4+").forEach { (valNum, lbl) ->
                            val selected = ulcerCount == valNum
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable {
                                        ulcerCount = valNum
                                        if (valNum == 0) {
                                            painSlider = 0f
                                            severity = SeverityLevel.NONE
                                            change = UlcerChange.NO_ULCERS
                                        } else if (severity == SeverityLevel.NONE) {
                                            severity = SeverityLevel.MILD
                                            if (change == UlcerChange.NO_ULCERS) change = UlcerChange.SAME
                                        }
                                    }
                                    .testTag("ulcer_count_$valNum"),
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        lbl,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Overall pain: ${painSlider.roundToInt()} / 10", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = painSlider,
                        onValueChange = { painSlider = it },
                        valueRange = 0f..10f,
                        steps = 9,
                        modifier = Modifier.testTag("ulcer_pain_slider")
                    )

                    Spacer(Modifier.height(6.dp))
                    Text("Overall severity", style = MaterialTheme.typography.labelLarge)
                    ChipSelectRow(
                        items = SeverityLevel.entries,
                        selected = severity,
                        labelOf = { it.label },
                        onSelect = { severity = it }
                    )

                    Spacer(Modifier.height(10.dp))
                    Text("Change from yesterday", style = MaterialTheme.typography.labelLarge)
                    ChipSelectRow(
                        items = listOf(UlcerChange.IMPROVED, UlcerChange.SAME, UlcerChange.WORSENED, UlcerChange.NEW_ULCERS),
                        selected = change,
                        labelOf = { it.label },
                        onSelect = { change = it }
                    )

                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { showFunctionalDetails = !showFunctionalDetails },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (showFunctionalDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (showFunctionalDetails) "Hide eating/speaking impact" else "More details (eating, speaking, notes)")
                    }

                    AnimatedVisibility(visible = showFunctionalDetails) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("Eating difficulty", style = MaterialTheme.typography.labelLarge)
                            ChipSelectRow(SeverityLevel.entries, eatingDiff, { it.label }, { eatingDiff = it })

                            Text("Speaking difficulty", style = MaterialTheme.typography.labelLarge)
                            ChipSelectRow(SeverityLevel.entries, speakingDiff, { it.label }, { speakingDiff = it })

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Optional notes") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveDailyLog(
                                DailyUlcerLog(
                                    dateIso = selectedDateIso,
                                    timestampMillis = System.currentTimeMillis(),
                                    activeUlcerCount = ulcerCount,
                                    exactCountKnown = true,
                                    overallPain = painSlider.roundToInt(),
                                    overallSeverity = severity.key,
                                    changeFromYesterday = change.key,
                                    eatingDifficulty = eatingDiff.key,
                                    speakingDifficulty = speakingDiff.key,
                                    notes = notes.takeIf { it.isNotBlank() }
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ulcer_save_daily_button")
                    ) {
                        Text("Save daily ulcer status")
                    }
                }
            }

            // Individual active ulcers carry forward automatically!
            item {
                SectionHeaderRow(
                    title = "Active individual ulcers (${activeUlcers.size})",
                    subtitle = "Carry forward automatically until marked healed"
                )
            }

            if (activeUlcers.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Healing,
                        title = "No active individual ulcers",
                        message = "When a new ulcer appears, register it once to track its exact location, pain, size, photos, and healing duration.",
                        actionLabel = "Register new ulcer",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                items(activeUlcers, key = { it.id }) { ulcer ->
                    val duration = maxOf(1, AppDate.daysBetweenIso(ulcer.appearedDateIso, selectedDateIso) + 1)
                    val photoCount = allData.photos.count { it.ulcerId == ulcer.id }
                    val showTwoWeekWarning = duration >= 14
                    SectionCard(
                        borderColor = if (showTwoWeekWarning) sem.poor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedUlcerDetail = ulcer },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(ulcer.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        label = "Day $duration",
                                        color = if (showTwoWeekWarning) sem.poor else sem.intermediate,
                                        containerColor = if (showTwoWeekWarning) sem.poorContainer else sem.intermediateContainer
                                    )
                                    if (photoCount > 0) {
                                        Text("$photoCount photo${if (photoCount == 1) "" else "s"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${UlcerLocation.fromKey(ulcer.location).label} · Appeared ${AppDate.parseOrToday(ulcer.appearedDateIso).shortLabel()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Pain ${ulcer.currentPain}/10" + (ulcer.currentDiameterMm?.let { " · ~${it}mm" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { selectedUlcerDetail = ulcer }) {
                                Text("Details")
                            }
                        }

                        if (showTwoWeekWarning) {
                            Spacer(Modifier.height(8.dp))
                            MedicalNoteStrip(
                                text = "This ulcer has been active for $duration days. Oral ulcers lasting over two weeks should be assessed by a dentist or physician.",
                                isCaution = true
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        // Four quick follow-up actions
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickFollowUpChip("Better", sem.good, Modifier.weight(1f)) {
                                onFollowUp(ulcer.id, selectedDateIso, UlcerFollowUpStatus.BETTER, null, null, null)
                            }
                            QuickFollowUpChip("Same", sem.trackingBlue, Modifier.weight(1f)) {
                                onFollowUp(ulcer.id, selectedDateIso, UlcerFollowUpStatus.SAME, null, null, null)
                            }
                            QuickFollowUpChip("Worse", sem.poor, Modifier.weight(1f)) {
                                onFollowUp(ulcer.id, selectedDateIso, UlcerFollowUpStatus.WORSE, null, null, null)
                            }
                            QuickFollowUpChip("Healed", sem.good, Modifier.weight(1f), filled = true) {
                                onFollowUp(ulcer.id, selectedDateIso, UlcerFollowUpStatus.HEALED, 0, 0.0, null)
                            }
                        }
                    }
                }
            }

            // Healed ulcers history
            if (healedUlcers.isNotEmpty()) {
                item {
                    TextButton(
                        onClick = { showHealedSection = !showHealedSection },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Healed ulcers (${healedUlcers.size})")
                        Spacer(Modifier.width(4.dp))
                        Icon(if (showHealedSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                    }
                }
                if (showHealedSection) {
                    items(healedUlcers, key = { it.id }) { ulcer ->
                        val dur = ulcer.healedDateIso?.let { maxOf(1, AppDate.daysBetweenIso(ulcer.appearedDateIso, it)) }
                        SectionCard(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedUlcerDetail = ulcer },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${ulcer.code} · ${UlcerLocation.fromKey(ulcer.location).label}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        "${ulcer.appearedDateIso} → ${ulcer.healedDateIso ?: "?"}" + (dur?.let { " ($it days)" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill("Healed", sem.good, sem.goodContainer)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showAddDialog) {
        AddNewUlcerDialog(
            defaultDateIso = selectedDateIso,
            onDismiss = { showAddDialog = false },
            onSave = { loc, date, diam, pain, sev, desc, photoUri ->
                onAddNewUlcer(loc, date, diam, pain, sev, desc, photoUri)
                showAddDialog = false
            }
        )
    }

    selectedUlcerDetail?.let { current ->
        val fresh = allData.ulcers.firstOrNull { it.id == current.id } ?: current
        UlcerDetailDialog(
            ulcer = fresh,
            followUps = allData.followUps.filter { it.ulcerId == fresh.id },
            photos = allData.photos.filter { it.ulcerId == fresh.id }.sortedBy { it.timestampMillis },
            defaultDateIso = selectedDateIso,
            onDismiss = { selectedUlcerDetail = null },
            onLogFollowUp = { status, pain, diam, note ->
                onFollowUp(fresh.id, selectedDateIso, status, pain, diam, note)
            },
            onReopen = { onReopenUlcer(fresh.id) },
            onAddPhoto = { uri, caption -> onAddPhoto(fresh.id, selectedDateIso, uri, caption) },
            onDeletePhoto = onDeletePhoto,
            onDeleteUlcer = {
                onDeleteUlcer(fresh)
                selectedUlcerDetail = null
            }
        )
    }
}

@Composable
private fun QuickFollowUpChip(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (filled) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = if (!filled) BorderStroke(1.dp, accent.copy(alpha = 0.35f)) else null
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (filled) MaterialTheme.colorScheme.onPrimary else accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddNewUlcerDialog(
    defaultDateIso: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Double?, Int, String, String?, Uri?) -> Unit
) {
    var location by remember { mutableStateOf(UlcerLocation.INNER_LOWER_LIP) }
    var appearedDate by remember { mutableStateOf(defaultDateIso) }
    var diameterText by remember { mutableStateOf("") }
    var pain by remember { mutableFloatStateOf(4f) }
    var severity by remember { mutableStateOf(SeverityLevel.MILD) }
    var description by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register new ulcer") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("Anatomical location", style = MaterialTheme.typography.labelMedium)
                    ChipSelectRow(UlcerLocation.entries, location, { it.label }, { location = it })
                }
                item {
                    OutlinedTextField(
                        value = appearedDate,
                        onValueChange = { appearedDate = it },
                        label = { Text("Date appeared (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = diameterText,
                        onValueChange = { diameterText = it },
                        label = { Text("Approximate diameter (mm, optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Initial pain: ${pain.roundToInt()}/10", style = MaterialTheme.typography.labelMedium)
                    Slider(value = pain, onValueChange = { pain = it }, valueRange = 0f..10f, steps = 9)
                }
                item {
                    Text("Initial severity", style = MaterialTheme.typography.labelMedium)
                    ChipSelectRow(SeverityLevel.ulcerSeverities(), severity, { it.label }, { severity = it })
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                }
                item {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (photoUri != null) "Photo selected (tap to change)" else "Add optional photo")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val safeDate = AppDate.parseOrNull(appearedDate)?.toIso() ?: defaultDateIso
                onSave(
                    location.key,
                    safeDate,
                    diameterText.toDoubleOrNull(),
                    pain.roundToInt(),
                    severity.key,
                    description.takeIf { it.isNotBlank() },
                    photoUri
                )
            }) { Text("Register") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun UlcerDetailDialog(
    ulcer: UlcerEntity,
    followUps: List<UlcerFollowUp>,
    photos: List<UlcerPhoto>,
    defaultDateIso: String,
    onDismiss: () -> Unit,
    onLogFollowUp: (UlcerFollowUpStatus, Int?, Double?, String?) -> Unit,
    onReopen: () -> Unit,
    onAddPhoto: (Uri, String?) -> Unit,
    onDeletePhoto: (UlcerPhoto) -> Unit,
    onDeleteUlcer: () -> Unit
) {
    var pain by remember { mutableFloatStateOf(ulcer.currentPain.toFloat()) }
    var diamText by remember { mutableStateOf(ulcer.currentDiameterMm?.toString() ?: "") }
    var note by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(UlcerFollowUpStatus.SAME) }
    var confirmDelete by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAddPhoto(uri, "Follow-up $defaultDateIso")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(ulcer.code)
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ulcer")
                }
            }
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(
                        "${UlcerLocation.fromKey(ulcer.location).label}\nAppeared: ${ulcer.appearedDateIso}" +
                            (ulcer.healedDateIso?.let { "\nHealed: $it (${maxOf(1, AppDate.daysBetweenIso(ulcer.appearedDateIso, it))} days)" } ?: "\nStatus: Active"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!ulcer.description.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(ulcer.description, style = MaterialTheme.typography.bodySmall)
                    }
                }

                // Chronological photograph diary
                item {
                    HorizontalDivider()
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Photograph diary (${photos.size})", style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add photo")
                        }
                    }
                    if (photos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(photos, key = { it.id }) { p ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box {
                                        Image(
                                            painter = rememberAsyncImagePainter(model = File(p.localFilePath)),
                                            contentDescription = "Ulcer photo from ${p.dateIso}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(92.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                        IconButton(
                                            onClick = { onDeletePhoto(p) },
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete photo",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(p.dateIso, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        Text("No photos yet (optional).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Detailed follow-up update
                if (ulcer.isActive) {
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(4.dp))
                        Text("Log detailed update ($defaultDateIso)", style = MaterialTheme.typography.labelLarge)
                        ChipSelectRow(UlcerFollowUpStatus.entries, status, { it.label }, { status = it })
                        Text("Pain: ${pain.roundToInt()}/10", style = MaterialTheme.typography.labelSmall)
                        Slider(value = pain, onValueChange = { pain = it }, valueRange = 0f..10f, steps = 9)
                        OutlinedTextField(
                            value = diamText,
                            onValueChange = { diamText = it },
                            label = { Text("Diameter mm (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text("Note (optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onLogFollowUp(status, pain.roundToInt(), diamText.toDoubleOrNull(), note.takeIf { it.isNotBlank() })
                                note = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save follow-up") }
                    }
                } else {
                    item {
                        OutlinedButton(onClick = onReopen, modifier = Modifier.fillMaxWidth()) {
                            Text("Reopen as active ulcer")
                        }
                    }
                }

                if (followUps.isNotEmpty()) {
                    item {
                        HorizontalDivider()
                        Text("Follow-up history", style = MaterialTheme.typography.labelLarge)
                    }
                    items(followUps.take(10), key = { it.id }) { fu ->
                        Text(
                            "${fu.dateIso}: ${UlcerFollowUpStatus.fromKey(fu.status).label}" +
                                (fu.pain?.let { " · Pain $it/10" } ?: "") +
                                (fu.diameterMm?.let { " · ${it}mm" } ?: "") +
                                (fu.notes?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${ulcer.code}?") },
            text = { Text("This removes this ulcer, its follow-ups, and linked photos.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteUlcer()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}
