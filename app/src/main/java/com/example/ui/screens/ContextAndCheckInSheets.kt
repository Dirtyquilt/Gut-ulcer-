package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyContext
import com.example.data.local.MedicationRecord
import com.example.data.model.EveningBowelStatus
import com.example.data.model.EveningEventType
import com.example.data.model.LevelThree
import com.example.data.model.MedicationType
import com.example.ui.components.ChipSelectRow
import com.example.util.AppDate
import kotlin.math.roundToInt

/**
 * 3-question optional Evening Check-In sheet.
 * Fills missing daily summary data WITHOUT overwriting detailed bowel/ulcer entries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EveningCheckInSheet(
    dateIso: String,
    existingContext: DailyContext?,
    onDismiss: () -> Unit,
    onSave: (bowel: String, ulcer: String, event: String, notes: String?) -> Unit
) {
    var bowel by remember {
        mutableStateOf(EveningBowelStatus.fromKey(existingContext?.eveningBowelSummary) ?: EveningBowelStatus.GOOD)
    }
    var ulcer by remember {
        mutableStateOf(existingContext?.eveningUlcerSummary ?: "NO_ULCERS")
    }
    var event by remember {
        mutableStateOf(EveningEventType.fromKey(existingContext?.eveningUnusualEvent) ?: EveningEventType.NOTHING)
    }
    var notes by remember { mutableStateOf("") }

    val ulcerOptions = listOf(
        "NO_ULCERS" to "No ulcers",
        "IMPROVED" to "Improved",
        "SAME" to "Same",
        "WORSENED" to "Worsened",
        "NEW_ULCERS" to "New ulcers"
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Evening check-in · ${AppDate.parseOrToday(dateIso).shortLabel()}", style = MaterialTheme.typography.headlineSmall)
            Text(
                "3 quick questions to fill gaps without overwriting detailed logs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("1. Overall bowel function today", style = MaterialTheme.typography.labelLarge)
            ChipSelectRow(EveningBowelStatus.entries, bowel, { it.label }, { bowel = it })

            Text("2. Overall ulcer status", style = MaterialTheme.typography.labelLarge)
            ChipSelectRow(
                items = ulcerOptions,
                selected = ulcerOptions.firstOrNull { it.first == ulcer },
                labelOf = { it.second },
                onSelect = { ulcer = it.first }
            )

            Text("3. Any unusual events?", style = MaterialTheme.typography.labelLarge)
            ChipSelectRow(EveningEventType.entries, event, { it.label }, { event = it })

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Optional quick note") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )

            Button(
                onClick = {
                    onSave(bowel.key, ulcer, event.key, notes.takeIf { it.isNotBlank() })
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("evening_checkin_save_button")
            ) {
                Text("Save evening check-in")
            }
        }
    }
}

/**
 * Optional Daily Contextual Variables questionnaire & Medication/Supplement manager.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyContextSheet(
    dateIso: String,
    existing: DailyContext?,
    medications: List<MedicationRecord>,
    onDismiss: () -> Unit,
    onSaveContext: (DailyContext) -> Unit,
    onSaveMedication: (MedicationRecord) -> Unit,
    onDeleteMedication: (MedicationRecord) -> Unit
) {
    var waterText by remember { mutableStateOf(existing?.waterLitres?.toString() ?: "") }
    var fibre by remember { mutableStateOf(LevelThree.fromKey(existing?.dietaryFibre)) }
    var fruitsVeg by remember { mutableStateOf(LevelThree.fromKey(existing?.fruitsAndVeg)) }
    var spicy by remember { mutableStateOf(existing?.spicyOrAcidicFood) }
    var outsideFood by remember { mutableStateOf(existing?.outsideFood) }
    var sleepHoursText by remember { mutableStateOf(existing?.sleepHours?.toString() ?: "") }
    var sleepQualitySet by remember { mutableStateOf(existing?.sleepQuality != null) }
    var sleepQuality by remember { mutableFloatStateOf((existing?.sleepQuality ?: 5).toFloat()) }
    var stressSet by remember { mutableStateOf(existing?.stress != null) }
    var stress by remember { mutableFloatStateOf((existing?.stress ?: 5).toFloat()) }
    var activity by remember { mutableStateOf(LevelThree.fromKey(existing?.physicalActivity)) }
    var fever by remember { mutableStateOf(existing?.feverOrIllness) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var showAddMed by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Daily context · ${AppDate.parseOrToday(dateIso).shortLabel()}", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "All fields are optional — used to spot confounding factors over time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = waterText,
                        onValueChange = { waterText = it },
                        label = { Text("Water (L)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sleepHoursText,
                        onValueChange = { sleepHoursText = it },
                        label = { Text("Sleep (hrs)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text("Dietary fibre", style = MaterialTheme.typography.labelLarge)
                ChipSelectRow(LevelThree.entries, fibre, { it.label }, { fibre = if (fibre == it) null else it })
            }

            item {
                Text("Fruits & vegetables", style = MaterialTheme.typography.labelLarge)
                ChipSelectRow(LevelThree.entries, fruitsVeg, { it.label }, { fruitsVeg = if (fruitsVeg == it) null else it })
            }

            item {
                Text("Physical activity", style = MaterialTheme.typography.labelLarge)
                ChipSelectRow(LevelThree.entries, activity, { it.label }, { activity = if (activity == it) null else it })
            }

            item {
                TriStateBoolRow("Spicy or acidic food", spicy) { spicy = it }
                Spacer(Modifier.height(6.dp))
                TriStateBoolRow("Outside food", outsideFood) { outsideFood = it }
                Spacer(Modifier.height(6.dp))
                TriStateBoolRow("Fever or illness", fever) { fever = it }
            }

            item {
                Text(
                    if (sleepQualitySet) "Sleep quality: ${sleepQuality.roundToInt()}/10" else "Sleep quality (tap slider to record)",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = sleepQuality,
                    onValueChange = { sleepQuality = it; sleepQualitySet = true },
                    valueRange = 0f..10f,
                    steps = 9
                )

                Text(
                    if (stressSet) "Stress level: ${stress.roundToInt()}/10" else "Stress level (tap slider to record)",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = stress,
                    onValueChange = { stress = it; stressSet = true },
                    valueRange = 0f..10f,
                    steps = 9
                )
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Other observations / unusual events") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }

            // Medications & supplements
            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Medications & supplements", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { showAddMed = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Add")
                    }
                }
            }

            items(medications, key = { it.id }) { m ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${m.name} (${m.type.lowercase().replaceFirstChar { it.uppercase() }})", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            listOfNotNull(m.dose.takeIf { it.isNotBlank() }, "${m.startDateIso} → ${m.endDateIso ?: "ongoing"}").joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteMedication(m) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove medication", modifier = Modifier.size(18.dp))
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onSaveContext(
                            (existing ?: DailyContext(dateIso = dateIso, updatedAtMillis = System.currentTimeMillis())).copy(
                                updatedAtMillis = System.currentTimeMillis(),
                                waterLitres = waterText.toDoubleOrNull(),
                                dietaryFibre = fibre?.key,
                                fruitsAndVeg = fruitsVeg?.key,
                                spicyOrAcidicFood = spicy,
                                outsideFood = outsideFood,
                                sleepHours = sleepHoursText.toDoubleOrNull(),
                                sleepQuality = if (sleepQualitySet) sleepQuality.roundToInt() else null,
                                stress = if (stressSet) stress.roundToInt() else null,
                                physicalActivity = activity?.key,
                                feverOrIllness = fever,
                                notes = notes.takeIf { it.isNotBlank() }
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("context_save_button")
                ) {
                    Text("Save daily context")
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (showAddMed) {
        AddMedicationDialog(
            defaultStartDate = dateIso,
            onDismiss = { showAddMed = false },
            onSave = {
                onSaveMedication(it)
                showAddMed = false
            }
        )
    }
}

@Composable
private fun TriStateBoolRow(label: String, value: Boolean?, onChange: (Boolean?) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = value == true, onClick = { onChange(if (value == true) null else true) }, label = { Text("Yes") })
            FilterChip(selected = value == false, onClick = { onChange(if (value == false) null else false) }, label = { Text("No") })
        }
    }
}

@Composable
private fun AddMedicationDialog(
    defaultStartDate: String,
    onDismiss: () -> Unit,
    onSave: (MedicationRecord) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(MedicationType.MEDICATION) }
    var dose by remember { mutableStateOf("") }
    var start by remember { mutableStateOf(defaultStartDate) }
    var end by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add medication or supplement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipSelectRow(MedicationType.entries, type, { it.label }, { type = it })
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dose, onValueChange = { dose = it }, label = { Text("Dose (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End date (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            MedicationRecord(
                                name = name.trim(),
                                type = type.key,
                                dose = dose.trim(),
                                startDateIso = AppDate.parseOrNull(start)?.toIso() ?: defaultStartDate,
                                endDateIso = AppDate.parseOrNull(end)?.toIso()
                            )
                        )
                    }
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
