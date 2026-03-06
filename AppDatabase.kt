package com.focusapp.onesec.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// ─── Entities ───────────────────────────────────────────────────────────────

@Entity(tableName = "blocked_apps")
data class BlockedApp(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isEnabled: Boolean = true,
    val delaySeconds: Int = 5,
    val allowedDailyMinutes: Int = 0,
    val customMessage: String = "",
    val useSessionTimer: Boolean = false,      // if true, ask "কতক্ষণ?" before letting in
    val lockCooldownMinutes: Int = 5           // how long to lock after session expires
)

@Entity(tableName = "intercept_events")
data class InterceptEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val didProceed: Boolean,          // true = opened anyway, false = turned back
    val delayShown: Int
)

@Entity(tableName = "schedule_rules")
data class ScheduleRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val label: String,
    val daysOfWeek: String,           // comma-separated: "1,2,3,4,5" (Mon-Fri)
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val isEnabled: Boolean = true
)

// ─── DAOs ────────────────────────────────────────────────────────────────────

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appName ASC")
    fun getAllApps(): Flow<List<BlockedApp>>

    @Query("SELECT * FROM blocked_apps WHERE isEnabled = 1")
    suspend fun getEnabledApps(): List<BlockedApp>

    @Query("SELECT * FROM blocked_apps WHERE packageName = :pkg LIMIT 1")
    suspend fun getApp(pkg: String): BlockedApp?

    @Upsert
    suspend fun upsert(app: BlockedApp)

    @Delete
    suspend fun delete(app: BlockedApp)

    @Query("UPDATE blocked_apps SET isEnabled = :enabled WHERE packageName = :pkg")
    suspend fun setEnabled(pkg: String, enabled: Boolean)
}

@Dao
interface InterceptEventDao {
    @Query("SELECT * FROM intercept_events ORDER BY timestamp DESC")
    fun getAllEvents(): Flow<List<InterceptEvent>>

    @Query("SELECT * FROM intercept_events WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun getEventsSince(since: Long): Flow<List<InterceptEvent>>

    @Query("SELECT COUNT(*) FROM intercept_events WHERE packageName = :pkg AND timestamp >= :since")
    suspend fun countForApp(pkg: String, since: Long): Int

    @Query("SELECT COUNT(*) FROM intercept_events WHERE didProceed = 0 AND timestamp >= :since")
    suspend fun countTurnedBack(since: Long): Int

    @Query("SELECT COUNT(*) FROM intercept_events WHERE timestamp >= :since")
    suspend fun countTotal(since: Long): Int

    @Insert
    suspend fun insert(event: InterceptEvent)
}

@Dao
interface ScheduleRuleDao {
    @Query("SELECT * FROM schedule_rules WHERE packageName = :pkg")
    fun getRulesForApp(pkg: String): Flow<List<ScheduleRule>>

    @Query("SELECT * FROM schedule_rules")
    fun getAllRules(): Flow<List<ScheduleRule>>

    @Upsert
    suspend fun upsert(rule: ScheduleRule)

    @Delete
    suspend fun delete(rule: ScheduleRule)
}

// ─── Database ─────────────────────────────────────────────────────────────────

@Database(
    entities = [BlockedApp::class, InterceptEvent::class, ScheduleRule::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun blockedAppDao(): BlockedAppDao
    abstract fun interceptEventDao(): InterceptEventDao
    abstract fun scheduleRuleDao(): ScheduleRuleDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE blocked_apps ADD COLUMN customMessage TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE blocked_apps ADD COLUMN useSessionTimer INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE blocked_apps ADD COLUMN lockCooldownMinutes INTEGER NOT NULL DEFAULT 5")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "focus_database"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
