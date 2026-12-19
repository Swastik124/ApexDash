package com.guerrilla.companion.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Manually entered by the rider. Never presented as bike telemetry. */
@Entity data class ServiceReminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dueDate: String
)

/** Written by ride recording (Phase 4). Empty in Phase 1. */
@Entity data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val distanceKm: Double,
    val durationMin: Int
)

data class TripStats(val count: Int, val km: Double)

@Dao interface ReminderDao {
    @Query("SELECT * FROM ServiceReminder ORDER BY dueDate") fun all(): Flow<List<ServiceReminder>>
    @Insert suspend fun insert(r: ServiceReminder)
    @Delete suspend fun delete(r: ServiceReminder)
}

@Dao interface TripDao {
    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(distanceKm),0) AS km FROM Trip") fun stats(): Flow<TripStats>
}

/** A Bluetooth device the rider chose to remember (helmet headset, bike, etc.). */
@Entity data class SavedDevice(@PrimaryKey val address: String, val name: String, val lastSeen: Long)

@Dao interface DeviceDao {
    @Query("SELECT * FROM SavedDevice ORDER BY lastSeen DESC") fun all(): Flow<List<SavedDevice>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(d: SavedDevice)
    @Delete suspend fun delete(d: SavedDevice)
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `SavedDevice` (`address` TEXT NOT NULL, `name` TEXT NOT NULL, `lastSeen` INTEGER NOT NULL, PRIMARY KEY(`address`))")
    }
}

@Database(entities = [ServiceReminder::class, Trip::class, SavedDevice::class], version = 2, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun reminders(): ReminderDao
    abstract fun trips(): TripDao
    abstract fun devices(): DeviceDao
    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "guerrilla.db").addMigrations(MIGRATION_1_2).build().also { inst = it }
        }
    }
}

const val DEFAULT_ACCENT = 0xFFD32F2F.toInt()
data class Prefs(val themeMode: Int, val accent: Int) // themeMode: 0 system, 1 dark, 2 light

private val Context.ds: DataStore<Preferences> by preferencesDataStore("settings")

class SettingsRepo(private val c: Context) {
    private val MODE = intPreferencesKey("mode")
    private val ACCENT = intPreferencesKey("accent")
    val flow: Flow<Prefs> = c.ds.data.map { Prefs(it[MODE] ?: 0, it[ACCENT] ?: DEFAULT_ACCENT) }
    suspend fun setMode(m: Int) { c.ds.edit { it[MODE] = m } }
    suspend fun setAccent(a: Int) { c.ds.edit { it[ACCENT] = a } }
}
