package com.raja.babytracker

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.raja.babytracker.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class BabyViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).eventDao()

    val allEvents = dao.allEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayEvents = dao.eventsSince(startOfToday())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weights = dao.eventsOfType(EventType.WEIGHT)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaccinesDone = dao.eventsOfType(EventType.VACCINE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ongoingSleep = dao.ongoingSleep()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val ongoingFeed = dao.ongoingFeed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private fun startOfToday(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Start a live feeding session — ml is filled in when it finishes. */
    fun startFeed() = viewModelScope.launch {
        dao.insert(Event(type = EventType.FEED, timestamp = now(), value = null))
    }

    /** Finish the live session: record ml and computed duration. */
    fun finishFeed(ongoing: Event, ml: Int, endTime: Long = now()) = viewModelScope.launch {
        val duration = ((endTime - ongoing.timestamp) / 60_000L).toInt().coerceAtLeast(1)
        dao.update(ongoing.copy(value = ml.toDouble(), durationMin = duration))
        rescheduleReminderIfNewest(ongoing.timestamp)
    }

    /** Abort a session started by mistake. */
    fun discardFeed(ongoing: Event) = viewModelScope.launch { dao.delete(ongoing) }

    fun logFeed(ml: Int, timestamp: Long = now(), durationMin: Int? = null) =
        viewModelScope.launch {
            dao.insert(
                Event(
                    type = EventType.FEED, timestamp = timestamp,
                    value = ml.toDouble(), durationMin = durationMin
                )
            )
            rescheduleReminderIfNewest(timestamp)
        }

    fun logPump(ml: Int, timestamp: Long = now()) = viewModelScope.launch {
        dao.insert(Event(type = EventType.PUMP, timestamp = timestamp, value = ml.toDouble()))
    }

    /**
     * If this feed is the most recent one, restart the reminder countdown from
     * its timestamp — so a feed logged as "1 hour ago" rings (interval − 1h)
     * from now. If the interval has already fully elapsed (a truly old
     * backfilled entry), leave the existing alarm alone.
     */
    private fun rescheduleReminderIfNewest(timestamp: Long) {
        val app = getApplication<Application>()
        if (!ReminderManager.isEnabled(app)) return
        val newestFeed = allEvents.value
            .filter { it.type == EventType.FEED }
            .maxOfOrNull { it.timestamp } ?: 0L
        val isNewest = timestamp >= newestFeed
        val stillInFuture =
            timestamp + ReminderManager.intervalMinutes(app) * 60_000L > now()
        if (isNewest && stillInFuture) {
            ReminderManager.schedule(app, timestamp)
        }
    }

    fun logPee() = viewModelScope.launch {
        dao.insert(Event(type = EventType.PEE, timestamp = now()))
    }

    fun logPotty() = viewModelScope.launch {
        dao.insert(Event(type = EventType.POTTY, timestamp = now()))
    }

    fun startSleep() = viewModelScope.launch {
        dao.insert(Event(type = EventType.SLEEP, timestamp = now(), value = null))
    }

    fun stopSleep(ongoing: Event) = viewModelScope.launch {
        val minutes = (now() - ongoing.timestamp) / 60000.0
        dao.update(ongoing.copy(value = minutes.coerceAtLeast(1.0)))
    }

    fun logWeight(kg: Double) = viewModelScope.launch {
        dao.insert(Event(type = EventType.WEIGHT, timestamp = now(), value = kg))
    }

    fun logMedicine(name: String) = viewModelScope.launch {
        dao.insert(Event(type = EventType.MEDICINE, timestamp = now(), note = name))
    }

    fun markVaccine(id: String) = viewModelScope.launch {
        dao.insert(Event(type = EventType.VACCINE, timestamp = now(), note = id))
    }

    fun unmarkVaccine(id: String) = viewModelScope.launch {
        vaccinesDone.value.filter { it.note == id }.forEach { dao.delete(it) }
    }

    fun delete(event: Event) = viewModelScope.launch { dao.delete(event) }

    // ---- Backup: CSV export / import ----

    suspend fun exportCsv(): String = withContext(Dispatchers.IO) {
        val events = dao.allOnce()
        buildString {
            appendLine("type,timestamp,datetime,value,note,durationMin")
            events.forEach { e ->
                val readable = Instant.ofEpochMilli(e.timestamp)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                appendLine(
                    "${e.type},${e.timestamp},$readable," +
                        "${e.value ?: ""},${csvEscape(e.note ?: "")},${e.durationMin ?: ""}"
                )
            }
        }
    }

    /** Returns how many new entries were added (exact duplicates are skipped). */
    suspend fun importCsv(text: String): Int = withContext(Dispatchers.IO) {
        fun keyOf(e: Event) = "${e.type}|${e.timestamp}|${e.value}|${e.note}"
        val existing = dao.allOnce().map { keyOf(it) }.toHashSet()
        var added = 0
        text.lineSequence().drop(1).forEach { line ->
            if (line.isBlank()) return@forEach
            val cols = parseCsvLine(line)
            if (cols.size < 2) return@forEach
            val type = runCatching { EventType.valueOf(cols[0].trim()) }.getOrNull()
                ?: return@forEach
            val ts = cols[1].trim().toLongOrNull() ?: return@forEach
            // cols[2] is the human-readable datetime — ignored on import
            val value = cols.getOrNull(3)?.trim()
                ?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()
            val note = cols.getOrNull(4)?.takeIf { it.isNotEmpty() }
            val duration = cols.getOrNull(5)?.trim()
                ?.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val event = Event(
                type = type, timestamp = ts, value = value,
                note = note, durationMin = duration
            )
            if (keyOf(event) !in existing) {
                dao.insert(event)
                existing.add(keyOf(event))
                added++
            }
        }
        added
    }

    private fun csvEscape(field: String): String =
        if (field.contains(',') || field.contains('"') || field.contains('\n'))
            "\"" + field.replace("\"", "\"\"") + "\""
        else field

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"'); i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> { out.add(sb.toString()); sb.clear() }
                else -> sb.append(c)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }

    private fun now() = System.currentTimeMillis()
}
