package com.mnml.launcher.data.pages

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

private val Context.habitsDataStore: DataStore<Preferences> by preferencesDataStore(name = "mnml_habits_store")

@Immutable
data class HabitItem(
    val id: String,
    val title: String,
    val completedDays: Set<String> = emptySet(), // ISO-8601 "YYYY-MM-DD"
    val createdAt: Long = 0L
)

@Immutable
data class GameBestScores(
    val best2048: Int = 0,
    val bestSnake: Int = 0,
    val bestMinesSeconds: Int? = null
)

object HabitsLogic {

    fun todayIso(): String = LocalDate.now().toString()

    fun lastNDays(days: Int, today: LocalDate = LocalDate.now()): List<LocalDate> =
        (days - 1 downTo 0).map { today.minusDays(it.toLong()) }

    /**
     * Counts consecutive completed days ending today (or ending yesterday if today isn't checked yet).
     */
    fun calculateStreak(completedDays: Set<String>, today: LocalDate = LocalDate.now()): Int {
        if (completedDays.isEmpty()) return 0
        var cursor = if (today.toString() in completedDays) {
            today
        } else if (today.minusDays(1).toString() in completedDays) {
            today.minusDays(1)
        } else {
            return 0
        }
        var streak = 0
        while (cursor.toString() in completedDays) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun toggleDate(item: HabitItem, dateIso: String): HabitItem {
        val updated = item.completedDays.toMutableSet()
        if (!updated.add(dateIso)) {
            updated.remove(dateIso)
        }
        // Keep last 400 days to avoid unbounded growth
        val trimmed = if (updated.size > 400) {
            updated.sorted().takeLast(400).toSet()
        } else {
            updated
        }
        return item.copy(completedDays = trimmed)
    }

    fun encodeHabits(items: List<HabitItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val daysArr = JSONArray()
            item.completedDays.sorted().forEach { daysArr.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("days", daysArr)
                    put("createdAt", item.createdAt)
                }
            )
        }
        return arr.toString()
    }

    fun decodeHabits(raw: String?): List<HabitItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val title = obj.optString("title", "")
                    if (id.isBlank() || title.isBlank()) continue
                    val daysJson = obj.optJSONArray("days")
                    val days = buildSet {
                        if (daysJson != null) {
                            for (j in 0 until daysJson.length()) {
                                val d = daysJson.optString(j, "")
                                if (d.isNotBlank()) add(d)
                            }
                        }
                    }
                    add(
                        HabitItem(
                            id = id,
                            title = title,
                            completedDays = days,
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Local DataStore repository for Daily Habits and Mini Games high scores (100% offline, zero permissions).
 */
class HabitsAndGamesRepository(private val context: Context) {

    private object Keys {
        val HABITS_JSON = stringPreferencesKey("habits_json")
        val BEST_2048 = intPreferencesKey("best_2048")
        val BEST_SNAKE = intPreferencesKey("best_snake")
        val BEST_MINES_SECONDS = intPreferencesKey("best_mines_seconds")
    }

    val habitsFlow: Flow<List<HabitItem>> = context.habitsDataStore.data.map { prefs ->
        HabitsLogic.decodeHabits(prefs[Keys.HABITS_JSON])
    }

    val gameBestScoresFlow: Flow<GameBestScores> = context.habitsDataStore.data.map { prefs ->
        GameBestScores(
            best2048 = prefs[Keys.BEST_2048] ?: 0,
            bestSnake = prefs[Keys.BEST_SNAKE] ?: 0,
            bestMinesSeconds = prefs[Keys.BEST_MINES_SECONDS]?.takeIf { it > 0 }
        )
    }

    suspend fun addHabit(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        context.habitsDataStore.edit { prefs ->
            val current = HabitsLogic.decodeHabits(prefs[Keys.HABITS_JSON]).toMutableList()
            current.add(
                HabitItem(
                    id = UUID.randomUUID().toString(),
                    title = trimmed,
                    completedDays = emptySet(),
                    createdAt = System.currentTimeMillis()
                )
            )
            prefs[Keys.HABITS_JSON] = HabitsLogic.encodeHabits(current)
        }
    }

    suspend fun toggleHabitToday(habitId: String) {
        val today = HabitsLogic.todayIso()
        context.habitsDataStore.edit { prefs ->
            val current = HabitsLogic.decodeHabits(prefs[Keys.HABITS_JSON]).map { item ->
                if (item.id == habitId) HabitsLogic.toggleDate(item, today) else item
            }
            prefs[Keys.HABITS_JSON] = HabitsLogic.encodeHabits(current)
        }
    }

    suspend fun deleteHabit(habitId: String) {
        context.habitsDataStore.edit { prefs ->
            val current = HabitsLogic.decodeHabits(prefs[Keys.HABITS_JSON]).filterNot { it.id == habitId }
            prefs[Keys.HABITS_JSON] = HabitsLogic.encodeHabits(current)
        }
    }

    suspend fun record2048Score(score: Int) {
        if (score <= 0) return
        context.habitsDataStore.edit { prefs ->
            val current = prefs[Keys.BEST_2048] ?: 0
            if (score > current) prefs[Keys.BEST_2048] = score
        }
    }

    suspend fun recordSnakeScore(score: Int) {
        if (score <= 0) return
        context.habitsDataStore.edit { prefs ->
            val current = prefs[Keys.BEST_SNAKE] ?: 0
            if (score > current) prefs[Keys.BEST_SNAKE] = score
        }
    }

    suspend fun recordMinesWinTime(seconds: Int) {
        val safeSec = seconds.coerceAtLeast(1)
        context.habitsDataStore.edit { prefs ->
            val current = prefs[Keys.BEST_MINES_SECONDS]
            if (current == null || current <= 0 || safeSec < current) {
                prefs[Keys.BEST_MINES_SECONDS] = safeSec
            }
        }
    }
}
