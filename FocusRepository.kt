package com.focusapp.onesec.data

import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class FocusRepository(private val db: AppDatabase) {

    // ── Blocked Apps ──────────────────────────────────────────────────────────
    fun getAllBlockedApps(): Flow<List<BlockedApp>> = db.blockedAppDao().getAllApps()

    suspend fun getEnabledApps(): List<BlockedApp> = db.blockedAppDao().getEnabledApps()

    suspend fun addBlockedApp(app: BlockedApp) = db.blockedAppDao().upsert(app)

    suspend fun removeBlockedApp(app: BlockedApp) = db.blockedAppDao().delete(app)

    suspend fun toggleApp(packageName: String, enabled: Boolean) =
        db.blockedAppDao().setEnabled(packageName, enabled)

    suspend fun getBlockedApp(packageName: String): BlockedApp? =
        db.blockedAppDao().getApp(packageName)

    // ── Intercept Events ──────────────────────────────────────────────────────
    fun getRecentEvents(daysBack: Int = 7): Flow<List<InterceptEvent>> {
        val since = System.currentTimeMillis() - (daysBack * 86_400_000L)
        return db.interceptEventDao().getEventsSince(since)
    }

    suspend fun logEvent(event: InterceptEvent) = db.interceptEventDao().insert(event)

    suspend fun getTodayStats(): Pair<Int, Int> {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.timeInMillis
        val total = db.interceptEventDao().countTotal(startOfDay)
        val turnedBack = db.interceptEventDao().countTurnedBack(startOfDay)
        return Pair(total, turnedBack)
    }

    // ── Schedule Rules ────────────────────────────────────────────────────────
    fun getAllRules(): Flow<List<ScheduleRule>> = db.scheduleRuleDao().getAllRules()

    suspend fun saveRule(rule: ScheduleRule) = db.scheduleRuleDao().upsert(rule)

    suspend fun deleteRule(rule: ScheduleRule) = db.scheduleRuleDao().delete(rule)

    // Check if current time falls within any schedule rule for this package
    fun isWithinSchedule(rules: List<ScheduleRule>, packageName: String): Boolean {
        val now = Calendar.getInstance()
        val currentDay = now.get(Calendar.DAY_OF_WEEK) // 1=Sun, 2=Mon...
        val currentHour = now.get(Calendar.HOUR_OF_DAY)
        val currentMin = now.get(Calendar.MINUTE)

        return rules.filter { it.packageName == packageName && it.isEnabled }
            .any { rule ->
                val days = rule.daysOfWeek.split(",").mapNotNull { it.trim().toIntOrNull() }
                val currentMinutes = currentHour * 60 + currentMin
                val startMinutes = rule.startHour * 60 + rule.startMinute
                val endMinutes = rule.endHour * 60 + rule.endMinute
                currentDay in days && currentMinutes in startMinutes..endMinutes
            }
    }
}
