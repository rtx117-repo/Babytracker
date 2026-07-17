package com.raja.babytracker.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.raja.babytracker.BabyViewModel
import com.raja.babytracker.ReminderManager
import com.raja.babytracker.data.Event
import com.raja.babytracker.data.EventType
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: BabyViewModel) {
    val today by vm.todayEvents.collectAsState()
    val all by vm.allEvents.collectAsState()
    val ongoingSleep by vm.ongoingSleep.collectAsState()
    val ongoingFeed by vm.ongoingFeed.collectAsState()

    var showFeedSheet by remember { mutableStateOf(false) }
    var showFinishFeedSheet by remember { mutableStateOf(false) }
    var showPumpSheet by remember { mutableStateOf(false) }
    var showMedSheet by remember { mutableStateOf(false) }

    // Tick every 30s so live timers stay fresh.
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) { delay(30_000); tick++ }
    }

    val lastFeed = all.firstOrNull { it.type == EventType.FEED && it.value != null }
    val lastPump = all.firstOrNull { it.type == EventType.PUMP }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))

        // ---- Hero: live feeding session, or time since last feed ----
        val heroText = remember(lastFeed, ongoingFeed, tick) {
            ongoingFeed?.let { "Feeding · ${sinceText(it.timestamp)}" }
                ?: lastFeed?.let { sinceText(it.timestamp) }
                ?: "No feeds yet"
        }
        val heroSub = ongoingFeed?.let { "started at ${timeText(it.timestamp)} — tap Finish when done" }
            ?: lastFeed?.let {
                "since last feed · ${it.value?.toInt() ?: 0} ml at ${timeText(it.timestamp)}"
            }
            ?: "Tap Feed below to start"
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = heroText,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = heroSub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                )
                lastPump?.let {
                    val pumpLine = remember(lastPump, tick) {
                        "Last pump · ${it.value?.toInt() ?: 0} ml, ${sinceText(it.timestamp)} ago"
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        pumpLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---- Quick actions ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val feeding = ongoingFeed != null
            QuickButton(
                label = if (feeding) "Finish" else "Feed",
                icon = if (feeding) Icons.Filled.Check else Icons.Filled.LocalDrink,
                modifier = Modifier.weight(1f), primary = true
            ) {
                if (feeding) showFinishFeedSheet = true else showFeedSheet = true
            }
            QuickButton(
                label = "Pee", icon = Icons.Filled.WaterDrop,
                modifier = Modifier.weight(1f)
            ) { vm.logPee() }
            QuickButton(
                label = "Potty", icon = Icons.Filled.Cloud,
                modifier = Modifier.weight(1f)
            ) { vm.logPotty() }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val sleeping = ongoingSleep != null
            QuickButton(
                label = if (sleeping) "Wake up" else "Sleep",
                icon = if (sleeping) Icons.Filled.WbSunny else Icons.Filled.Bedtime,
                modifier = Modifier.weight(1f),
                primary = sleeping
            ) {
                ongoingSleep?.let { vm.stopSleep(it) } ?: vm.startSleep()
            }
            QuickButton(
                label = "Pump", icon = Icons.Filled.Opacity,
                modifier = Modifier.weight(1f)
            ) { showPumpSheet = true }
            QuickButton(
                label = "Medicine", icon = Icons.Filled.Medication,
                modifier = Modifier.weight(1f)
            ) { showMedSheet = true }
        }

        ongoingSleep?.let {
            Spacer(Modifier.height(10.dp))
            key(tick) {
                Text(
                    "Sleeping for ${sinceText(it.timestamp)} 💤",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        ReminderCard(tick)

        Spacer(Modifier.height(20.dp))

        TodaySummary(today)

        Spacer(Modifier.height(12.dp))

        AllTimeSummary(all)

        Spacer(Modifier.height(24.dp))
    }

    if (showFeedSheet) {
        AmountSheet(
            title = "How much milk?",
            buttonLabel = "Log feed",
            lastAmount = lastFeed?.value?.toInt() ?: 60,
            showEndTime = true,
            // Can't start a second timer while one is running
            onStartTimer = if (ongoingFeed == null) {
                { vm.startFeed(); showFeedSheet = false }
            } else null,
            onDismiss = { showFeedSheet = false },
            onLog = { ml, time, duration ->
                vm.logFeed(ml, time, duration); showFeedSheet = false
            }
        )
    }
    ongoingFeed?.let { session ->
        if (showFinishFeedSheet) {
            FinishFeedSheet(
                session = session,
                lastAmount = lastFeed?.value?.toInt() ?: 60,
                onDismiss = { showFinishFeedSheet = false },
                onLog = { ml -> vm.finishFeed(session, ml); showFinishFeedSheet = false },
                onManualEntry = { showFinishFeedSheet = false; showFeedSheet = true },
                onDiscard = { vm.discardFeed(session); showFinishFeedSheet = false }
            )
        }
    }
    if (showPumpSheet) {
        AmountSheet(
            title = "How much did you pump?",
            buttonLabel = "Log pumping",
            lastAmount = lastPump?.value?.toInt() ?: 60,
            onDismiss = { showPumpSheet = false },
            onLog = { ml, time, _ -> vm.logPump(ml, time); showPumpSheet = false }
        )
    }
    if (showMedSheet) {
        MedicineSheet(
            onDismiss = { showMedSheet = false },
            onLog = { vm.logMedicine(it); showMedSheet = false }
        )
    }
}

// ---- Feed reminder settings ----

@Composable
private fun ReminderCard(tick: Long) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(ReminderManager.isEnabled(context)) }
    var interval by remember { mutableStateOf(ReminderManager.intervalMinutes(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Enable either way — if denied, the alarm still runs silently
        // and the user can grant notifications later in settings.
        ReminderManager.enable(context, interval)
        enabled = true
    }

    fun turnOn() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ReminderManager.enable(context, interval)
            enabled = true
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Feed reminder", fontWeight = FontWeight.Bold)
                    Text(
                        "Rings ${intervalText(interval)} after each feed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { on ->
                        if (on) turnOn() else {
                            ReminderManager.disable(context); enabled = false
                        }
                    }
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                FilledTonalIconButton(onClick = {
                    interval = (interval - 30).coerceAtLeast(30)
                    if (enabled) ReminderManager.enable(context, interval)
                }) { Icon(Icons.Filled.Remove, "shorter") }

                Text(
                    intervalText(interval),
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                FilledTonalIconButton(onClick = {
                    interval = (interval + 30).coerceAtMost(12 * 60)
                    if (enabled) ReminderManager.enable(context, interval)
                }) { Icon(Icons.Filled.Add, "longer") }
            }

            if (enabled) {
                key(tick) {
                    val nextAt = ReminderManager.nextAt(context)
                    if (nextAt > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Next reminder at ${timeText(nextAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }
}

private fun intervalText(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

// ---- Quick action button ----

@Composable
private fun QuickButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val container = if (primary) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceVariant
    val content = if (primary) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurface

    Card(
        modifier = modifier.height(88.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        onClick = onClick
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = content)
            Spacer(Modifier.height(6.dp))
            Text(label, color = content, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---- Today summary ----

@Composable
private fun TodaySummary(today: List<Event>) {
    val feeds = today.filter { it.type == EventType.FEED && it.value != null }
    val totalMl = feeds.sumOf { it.value ?: 0.0 }.toInt()
    val pumps = today.filter { it.type == EventType.PUMP }
    val pumpedMl = pumps.sumOf { it.value ?: 0.0 }.toInt()
    val pees = today.count { it.type == EventType.PEE }
    val potties = today.count { it.type == EventType.POTTY }
    val sleepMin = today.filter { it.type == EventType.SLEEP }.sumOf { it.value ?: 0.0 }.toInt()

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("${feeds.size}", "feeds")
                Stat("$totalMl ml", "milk")
                Stat("${pumps.size}", "pumps")
                Stat("$pumpedMl ml", "pumped")
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("$pees", "pee")
                Stat("$potties", "potty")
                Stat(if (sleepMin >= 60) "${sleepMin / 60}h ${sleepMin % 60}m" else "${sleepMin}m", "sleep")
                Spacer(Modifier.width(1.dp))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- All-time running totals ----

@Composable
private fun AllTimeSummary(all: List<Event>) {
    if (all.isEmpty()) return

    val feeds = all.filter { it.type == EventType.FEED && it.value != null }
    val totalMilk = feeds.sumOf { it.value ?: 0.0 }
    val pumps = all.filter { it.type == EventType.PUMP }
    val totalPumped = pumps.sumOf { it.value ?: 0.0 }
    val pees = all.count { it.type == EventType.PEE }
    val potties = all.count { it.type == EventType.POTTY }
    val sleepMin = all.filter { it.type == EventType.SLEEP }.sumOf { it.value ?: 0.0 }.toInt()

    val firstDay = Instant.ofEpochMilli(all.minOf { it.timestamp })
        .atZone(ZoneId.systemDefault()).toLocalDate()
    val days = (java.time.temporal.ChronoUnit.DAYS.between(firstDay, LocalDate.now()) + 1)

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("All time", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Text(
                    "over $days ${if (days == 1L) "day" else "days"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("${feeds.size}", "feeds")
                Stat(mlText(totalMilk), "milk drank")
                Stat("${pumps.size}", "pumps")
                Stat(mlText(totalPumped), "pumped")
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("$pees", "pee")
                Stat("$potties", "potty")
                Stat(
                    if (sleepMin >= 60) "${sleepMin / 60}h" else "${sleepMin}m",
                    "sleep logged"
                )
                Spacer(Modifier.width(1.dp))
            }
        }
    }
}

/** 850 → "850 ml", 3240 → "3.24 L" */
private fun mlText(ml: Double): String =
    if (ml >= 1000) "%.2f L".format(ml / 1000.0) else "${ml.toInt()} ml"

// ---- Amount sheet (shared by Feed and Pump) with start/end time selection ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmountSheet(
    title: String,
    buttonLabel: String,
    lastAmount: Int,
    showEndTime: Boolean = false,
    onStartTimer: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onLog: (ml: Int, timestamp: Long, durationMin: Int?) -> Unit
) {
    val context = LocalContext.current
    var amountText by remember { mutableStateOf(lastAmount.toString()) }
    val amount = amountText.toIntOrNull() ?: 0
    // null = "now"; otherwise a user-picked epoch millis (can be a past day)
    var startTime by remember { mutableStateOf<Long?>(null) }
    var endTime by remember { mutableStateOf<Long?>(null) }

    fun pickDateTime(initial: Long?, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance()
        initial?.let { cal.timeInMillis = it }
        val dateDialog = DatePickerDialog(
            context,
            { _, year, month, day ->
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val picked = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        // Never allow a future time.
                        onPicked(minOf(picked.timeInMillis, System.currentTimeMillis()))
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
        dateDialog.datePicker.maxDate = System.currentTimeMillis()
        dateDialog.show()
    }

    // Duration derived from start & end, when both make sense.
    val effectiveStart = startTime ?: System.currentTimeMillis()
    val durationMin: Int? = endTime?.let { end ->
        val mins = ((end - effectiveStart) / 60_000L).toInt()
        if (mins in 1..(12 * 60)) mins else null
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ---- Live session shortcut: don't know the ml yet? Start a timer. ----
            if (onStartTimer != null) {
                Button(
                    onClick = onStartTimer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start feeding now — enter ml at the end", fontSize = 16.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(Modifier.weight(1f))
                    Text(
                        "  or log a finished feed  ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
            }

            Text(title, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { amountText = (amount - 10).coerceAtLeast(0).toString() },
                    modifier = Modifier.size(56.dp)
                ) { Icon(Icons.Filled.Remove, "less") }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { new ->
                        // digits only, max 4 chars — any exact value allowed
                        amountText = new.filter { it.isDigit() }.take(4)
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    suffix = { Text("ml", fontSize = 18.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .width(170.dp)
                        .padding(horizontal = 12.dp)
                )

                FilledTonalIconButton(
                    onClick = { amountText = (amount + 10).toString() },
                    modifier = Modifier.size(56.dp)
                ) { Icon(Icons.Filled.Add, "more") }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 120, 150).forEach { preset ->
                    AssistChip(
                        onClick = { amountText = preset.toString() },
                        label = { Text("$preset") }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ---- Start time ----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Start:", style = MaterialTheme.typography.labelLarge)
                FilterChip(
                    selected = startTime == null,
                    onClick = { startTime = null },
                    label = { Text("Now") }
                )
                FilterChip(
                    selected = startTime != null,
                    onClick = { pickDateTime(startTime) { startTime = it } },
                    label = {
                        Text(startTime?.let { feedTimeLabel(it) } ?: "Earlier…")
                    },
                    leadingIcon = { Icon(Icons.Filled.Schedule, null, Modifier.size(18.dp)) }
                )
            }

            // ---- Optional end time (feeds) ----
            if (showEndTime) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("End:", style = MaterialTheme.typography.labelLarge)
                    FilterChip(
                        selected = endTime == null,
                        onClick = { endTime = null },
                        label = { Text("Skip") }
                    )
                    FilterChip(
                        selected = endTime != null,
                        onClick = { pickDateTime(endTime ?: effectiveStart) { endTime = it } },
                        label = {
                            Text(
                                endTime?.let {
                                    feedTimeLabel(it) +
                                        (durationMin?.let { d -> " ($d min)" } ?: "")
                                } ?: "Set end…"
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Timer, null, Modifier.size(18.dp)) }
                    )
                }
                if (endTime != null && durationMin == null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "End must be after start",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    onLog(amount, startTime ?: System.currentTimeMillis(), durationMin)
                },
                enabled = amount > 0 && (endTime == null || durationMin != null),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text(buttonLabel, fontSize = 18.sp) }
        }
    }
}

// ---- Finish a live feeding session: now we know the ml ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinishFeedSheet(
    session: Event,
    lastAmount: Int,
    onDismiss: () -> Unit,
    onLog: (ml: Int) -> Unit,
    onManualEntry: () -> Unit,
    onDiscard: () -> Unit
) {
    var amountText by remember { mutableStateOf(lastAmount.toString()) }
    val amount = amountText.toIntOrNull() ?: 0
    val elapsedMin = ((System.currentTimeMillis() - session.timestamp) / 60_000L)
        .coerceAtLeast(1)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Feed finished — how much?",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Started at ${timeText(session.timestamp)} · ${elapsedMin} min",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = { amountText = (amount - 10).coerceAtLeast(0).toString() },
                    modifier = Modifier.size(56.dp)
                ) { Icon(Icons.Filled.Remove, "less") }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { new ->
                        amountText = new.filter { it.isDigit() }.take(4)
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    suffix = { Text("ml", fontSize = 18.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .width(170.dp)
                        .padding(horizontal = 12.dp)
                )
                FilledTonalIconButton(
                    onClick = { amountText = (amount + 10).toString() },
                    modifier = Modifier.size(56.dp)
                ) { Icon(Icons.Filled.Add, "more") }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 120, 150).forEach { preset ->
                    AssistChip(
                        onClick = { amountText = preset.toString() },
                        label = { Text("$preset") }
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { onLog(amount) },
                enabled = amount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Log feed · ${elapsedMin} min", fontSize = 18.sp) }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onManualEntry) {
                Text("Add a different feed manually (timer keeps running)")
            }
            TextButton(onClick = onDiscard) {
                Text("Discard — started by mistake",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun feedTimeLabel(timestamp: Long): String {
    val zdt = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    val date = zdt.toLocalDate()
    val time = zdt.format(DateTimeFormatter.ofPattern("h:mm a"))
    return when (date) {
        LocalDate.now() -> time
        LocalDate.now().minusDays(1) -> "Yesterday $time"
        else -> zdt.format(DateTimeFormatter.ofPattern("d MMM")) + " $time"
    }
}

// ---- Medicine sheet ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicineSheet(onDismiss: () -> Unit, onLog: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
        ) {
            Text("Medicine / vitamin", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Vitamin D", "Gripe water", "Paracetamol").forEach { preset ->
                    AssistChip(onClick = { name = preset }, label = { Text(preset) })
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { if (name.isNotBlank()) onLog(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Log", fontSize = 18.sp) }
        }
    }
}

// ---- helpers ----

fun sinceText(timestamp: Long): String {
    val mins = ((System.currentTimeMillis() - timestamp) / 60000).coerceAtLeast(0)
    val h = mins / 60
    val m = mins % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}

fun timeText(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("h:mm a"))
