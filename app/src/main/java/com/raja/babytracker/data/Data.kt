package com.raja.babytracker.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class EventType { FEED, PUMP, PEE, POTTY, SLEEP, WEIGHT, MEDICINE, VACCINE }

@Entity(tableName = "events")
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: EventType,
    /** Epoch millis when the event happened (or started, for sleep/feed). */
    val timestamp: Long,
    /** FEED: ml. WEIGHT: kg. SLEEP: duration in minutes (null = ongoing). */
    val value: Double? = null,
    /** MEDICINE: name. VACCINE: vaccine id. Otherwise free note. */
    val note: String? = null,
    /** FEED: how long the feed took, in minutes (optional). */
    val durationMin: Int? = null
)

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY timestamp DESC")
    fun allEvents(): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun eventsSince(since: Long): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE type = :type ORDER BY timestamp ASC")
    fun eventsOfType(type: EventType): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE type = 'SLEEP' AND value IS NULL LIMIT 1")
    fun ongoingSleep(): Flow<Event?>

    @Query("SELECT * FROM events WHERE type = 'FEED' AND value IS NULL LIMIT 1")
    fun ongoingFeed(): Flow<Event?>

    @Query("SELECT * FROM events ORDER BY timestamp ASC")
    suspend fun allOnce(): List<Event>

    @Insert
    suspend fun insert(event: Event): Long

    @Update
    suspend fun update(event: Event): Int

    @Delete
    suspend fun delete(event: Event): Int
}

@Database(entities = [Event::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN durationMin INTEGER")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "baby_tracker.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}

class Converters {
    @TypeConverter fun toType(v: String): EventType = EventType.valueOf(v)
    @TypeConverter fun fromType(t: EventType): String = t.name
}

/** Static vaccination schedule (IAP — India). Weeks are "due at" ages. */
data class VaccineDose(val id: String, val name: String, val dueLabel: String, val dueWeeks: Int)

val VACCINE_SCHEDULE = listOf(
    VaccineDose("bcg", "BCG", "At birth", 0),
    VaccineDose("opv0", "OPV 0", "At birth", 0),
    VaccineDose("hepb1", "Hepatitis B — 1", "At birth", 0),
    VaccineDose("dtp1", "DTwP / DTaP — 1", "6 weeks", 6),
    VaccineDose("ipv1", "IPV — 1", "6 weeks", 6),
    VaccineDose("hepb2", "Hepatitis B — 2", "6 weeks", 6),
    VaccineDose("hib1", "Hib — 1", "6 weeks", 6),
    VaccineDose("rota1", "Rotavirus — 1", "6 weeks", 6),
    VaccineDose("pcv1", "PCV — 1", "6 weeks", 6),
    VaccineDose("dtp2", "DTwP / DTaP — 2", "10 weeks", 10),
    VaccineDose("ipv2", "IPV — 2", "10 weeks", 10),
    VaccineDose("hib2", "Hib — 2", "10 weeks", 10),
    VaccineDose("rota2", "Rotavirus — 2", "10 weeks", 10),
    VaccineDose("pcv2", "PCV — 2", "10 weeks", 10),
    VaccineDose("dtp3", "DTwP / DTaP — 3", "14 weeks", 14),
    VaccineDose("ipv3", "IPV — 3", "14 weeks", 14),
    VaccineDose("hib3", "Hib — 3", "14 weeks", 14),
    VaccineDose("rota3", "Rotavirus — 3", "14 weeks", 14),
    VaccineDose("pcv3", "PCV — 3", "14 weeks", 14),
    VaccineDose("hepb3", "Hepatitis B — 3", "6 months", 26),
    VaccineDose("flu1", "Influenza — 1", "6 months", 26),
    VaccineDose("flu2", "Influenza — 2", "7 months", 30),
    VaccineDose("tcv", "Typhoid Conjugate", "6–9 months", 26),
    VaccineDose("mmr1", "MMR — 1", "9 months", 39),
    VaccineDose("heta1", "Hepatitis A — 1", "12 months", 52),
    VaccineDose("pcvb", "PCV Booster", "12–15 months", 52),
    VaccineDose("mmr2", "MMR — 2", "15 months", 65),
    VaccineDose("var1", "Varicella — 1", "15 months", 65),
    VaccineDose("dtpb1", "DTwP / DTaP Booster 1", "16–18 months", 70),
    VaccineDose("ipvb", "IPV Booster", "16–18 months", 70),
    VaccineDose("hibb", "Hib Booster", "16–18 months", 70)
)
