package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.ui.components.ChipSelectRow
import com.example.ui.components.MedicalNoteStrip
import com.example.util.AppDate
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onSetThemeMode: (String) -> Unit,
    onUpdateCriteria: (Int, Int, Int) -> Unit,
    onToggleReminder: (slot: String, enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onCreateBackup: (android.net.Uri) -> Unit,
    onRestoreBackup: (android.net.Uri) -> Unit,
    onClearAllData: () -> Unit
) {
    val context = LocalContext.current
    var pendingReminderSlot by remember { mutableStateOf<Triple<String, Int, Int>?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    var thresholdSlider by remember(preferences.poorBowelThreshold) { mutableFloatStateOf(preferences.poorBowelThreshold.toFloat()) }
    var minDaysSlider by remember(preferences.episodeMinDays) { mutableFloatStateOf(preferences.episodeMinDays.toFloat()) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingReminderSlot
        pendingReminderSlot = null
        if (granted && pending != null) {
            onToggleReminder(pending.first, true, pending.second, pending.third)
        }
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onCreateBackup(uri)
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackup(uri)
    }

    fun requestOrToggleReminder(slot: String, enabled: Boolean, hour: Int, minute: Int) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingReminderSlot = Triple(slot, hour, minute)
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleReminder(slot, enabled, hour, minute)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Settings, Export & Backup", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "All health records remain private and local on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Theme
            item {
                Text("Appearance", style = MaterialTheme.typography.titleSmall)
                ChipSelectRow(
                    items = listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark"),
                    selected = listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").firstOrNull { it.first == preferences.themeMode },
                    labelOf = { it.second },
                    onSelect = { onSetThemeMode(it.first) }
                )
            }

            // Export
            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Text("Export reports", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.weight(1f).testTag("settings_export_csv")
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("5 CSV files")
                    }
                    OutlinedButton(
                        onClick = onExportPdf,
                        modifier = Modifier.weight(1f).testTag("settings_export_pdf")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF report")
                    }
                }
            }

            // Backup & restore
            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Text("Local backup & restore", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Save a complete JSON copy to your device or drive so tracking history is safe.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { backupCreateLauncher.launch("gut_ulcer_backup_${AppDate.today().toIso()}.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup JSON")
                    }
                    OutlinedButton(
                        onClick = { backupRestoreLauncher.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
            }

            // Reminders
            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Text("Optional reminders", style = MaterialTheme.typography.titleSmall)
                ReminderToggleRow("Morning bowel entry", preferences.morningReminderHour, preferences.morningReminderMinute, preferences.morningReminderEnabled) {
                    requestOrToggleReminder("MORNING", it, preferences.morningReminderHour, preferences.morningReminderMinute)
                }
                ReminderToggleRow("Afternoon bowel entry", preferences.afternoonReminderHour, preferences.afternoonReminderMinute, preferences.afternoonReminderEnabled) {
                    requestOrToggleReminder("AFTERNOON", it, preferences.afternoonReminderHour, preferences.afternoonReminderMinute)
                }
                ReminderToggleRow("Night bowel entry", preferences.nightReminderHour, preferences.nightReminderMinute, preferences.nightReminderEnabled) {
                    requestOrToggleReminder("NIGHT", it, preferences.nightReminderHour, preferences.nightReminderMinute)
                }
                ReminderToggleRow("Evening ulcer assessment", preferences.eveningUlcerReminderHour, preferences.eveningUlcerReminderMinute, preferences.eveningUlcerReminderEnabled) {
                    requestOrToggleReminder("EVENING_ULCER", it, preferences.eveningUlcerReminderHour, preferences.eveningUlcerReminderMinute)
                }
            }

            // Episode criteria
            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Text("Episode detection criteria", style = MaterialTheme.typography.titleSmall)
                Text("Poor bowel score threshold: < ${thresholdSlider.roundToInt()}", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = thresholdSlider,
                    onValueChange = { thresholdSlider = it },
                    valueRange = 30f..65f,
                    steps = 6,
                    onValueChangeFinished = {
                        onUpdateCriteria(thresholdSlider.roundToInt(), minDaysSlider.roundToInt(), preferences.episodeWindowDays)
                    }
                )
                Text("Minimum consecutive days: ${minDaysSlider.roundToInt()}", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = minDaysSlider,
                    onValueChange = { minDaysSlider = it },
                    valueRange = 1f..5f,
                    steps = 3,
                    onValueChangeFinished = {
                        onUpdateCriteria(thresholdSlider.roundToInt(), minDaysSlider.roundToInt(), preferences.episodeWindowDays)
                    }
                )
            }

            // Safety note & Clear data
            item {
                MedicalNoteStrip(text = stringResource(R.string.medical_disclaimer_short))
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear all local records")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all local data?") },
            text = { Text("This permanently deletes all logged bowel movements, ulcers, photos, and context records on this device. Consider exporting a JSON backup first.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllData()
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ReminderToggleRow(
    label: String,
    hour: Int,
    minute: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("Daily at $timeStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
