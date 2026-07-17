package com.raja.babytracker.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.raja.babytracker.BabyViewModel
import com.raja.babytracker.data.Event
import com.raja.babytracker.data.EventType
import com.raja.babytracker.data.VACCINE_SCHEDULE
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(vm: BabyViewModel) {
    val events by vm.allEvents.collectAsState()
    var pendingDelete by remember { mutableStateOf<Event?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    val csv = vm.exportCsv()
                    context.contentResolver.openOutputStream(it)?.use { os ->
                        os.write(csv.toByteArray())
                    }
                    Toast.makeText(context, "Backup saved ✓", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    val text = context.contentResolver.openInputStream(it)
                        ?.bufferedReader()?.readText() ?: ""
                    val added = vm.importCsv(text)
                    Toast.makeText(
                        context,
                        if (added > 0) "Restored $added entries ✓" else "Nothing new to import",
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // ---- Backup bar ----
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val date = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
                    exportLauncher.launch("little-one-backup-$date.csv")
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.FileUpload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export backup")
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.FileDownload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restore")
            }
        }

        if (events.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Nothing logged yet.\nEverything you log appears here.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        HistoryList(events, onDelete = { pendingDelete = it })
    }

    pendingDelete?.let { event ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete entry?") },
            text = { Text("${eventTitle(event)} at ${timeText(event.timestamp)}") },
            confirmButton = {
                TextButton(onClick = { vm.delete(event); pendingDelete = null }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HistoryList(events: List<Event>, onDelete: (Event) -> Unit) {
    val grouped = events.groupBy {
        Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        grouped.forEach { (date, dayEvents) ->
            item(key = "header-$date") {
                Column(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
                    Text(
                        dayLabel(date),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        daySummary(dayEvents),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(dayEvents, key = { it.id }) { event ->
                EventRow(event, onDelete = { onDelete(event) })
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun EventRow(event: Event, onDelete: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                eventIcon(event.type),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(eventTitle(event), fontWeight = FontWeight.SemiBold)
                Text(
                    timeText(event.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun eventIcon(type: EventType): ImageVector = when (type) {
    EventType.FEED -> Icons.Filled.LocalDrink
    EventType.PUMP -> Icons.Filled.Opacity
    EventType.PEE -> Icons.Filled.WaterDrop
    EventType.POTTY -> Icons.Filled.Cloud
    EventType.SLEEP -> Icons.Filled.Bedtime
    EventType.WEIGHT -> Icons.Filled.MonitorWeight
    EventType.MEDICINE -> Icons.Filled.Medication
    EventType.VACCINE -> Icons.Filled.Vaccines
}

fun eventTitle(event: Event): String = when (event.type) {
    EventType.FEED -> event.value?.let {
        "Feed · ${it.toInt()} ml" + (event.durationMin?.let { d -> " · $d min" } ?: "")
    } ?: "Feed · in progress"
    EventType.PUMP -> "Pumped · ${event.value?.toInt() ?: 0} ml"
    EventType.PEE -> "Pee"
    EventType.POTTY -> "Potty"
    EventType.SLEEP -> event.value?.let {
        val m = it.toInt(); if (m >= 60) "Sleep · ${m / 60}h ${m % 60}m" else "Sleep · ${m}m"
    } ?: "Sleep · ongoing"
    EventType.WEIGHT -> "Weight · ${event.value} kg"
    EventType.MEDICINE -> "Medicine · ${event.note ?: ""}"
    EventType.VACCINE -> "Vaccine · ${VACCINE_SCHEDULE.find { it.id == event.note }?.name ?: event.note}"
}

private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
    }
}

/** Compact totals: "5 feeds · 420 ml · 2 pumps · 6 pee · 2 potty · 3h 20m sleep" */
private fun daySummary(dayEvents: List<Event>): String {
    val parts = mutableListOf<String>()

    val feeds = dayEvents.filter { it.type == EventType.FEED && it.value != null }
    if (feeds.isNotEmpty()) {
        val ml = feeds.sumOf { it.value ?: 0.0 }.toInt()
        parts += "${feeds.size} feeds · $ml ml"
    }
    val pumps = dayEvents.filter { it.type == EventType.PUMP }
    if (pumps.isNotEmpty()) {
        val ml = pumps.sumOf { it.value ?: 0.0 }.toInt()
        parts += "${pumps.size} pumps · $ml ml"
    }
    val pees = dayEvents.count { it.type == EventType.PEE }
    if (pees > 0) parts += "$pees pee"
    val potties = dayEvents.count { it.type == EventType.POTTY }
    if (potties > 0) parts += "$potties potty"
    val sleepMin = dayEvents.filter { it.type == EventType.SLEEP }
        .sumOf { it.value ?: 0.0 }.toInt()
    if (sleepMin > 0) {
        parts += if (sleepMin >= 60) "${sleepMin / 60}h ${sleepMin % 60}m sleep"
        else "${sleepMin}m sleep"
    }
    val meds = dayEvents.count { it.type == EventType.MEDICINE }
    if (meds > 0) parts += "$meds medicine"

    return parts.joinToString("  ·  ")
}
