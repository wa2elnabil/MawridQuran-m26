
package com.mawrid.quran.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Context.readingProgressDataStore by preferencesDataStore(
    name = "mawrid_reading_progress"
)

data class ReadingProgressSnapshot(
    val dailyGoal: Int,
    val todayVisitedPages: Set<Int>,
    val history: Map<String, Set<Int>>
) {
    val todayPagesRead: Int
        get() = todayVisitedPages.size

    val todayGoalReached: Boolean
        get() = todayPagesRead >= dailyGoal

    val todayProgress: Float
        get() = (todayPagesRead.toFloat() / dailyGoal.coerceAtLeast(1))
            .coerceIn(0f, 1f)
}

class ReadingProgressStore(
    private val context: Context
) {
    private object Keys {
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val HISTORY = stringPreferencesKey("daily_page_history")
    }

    private fun dateKey(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(date)

    private val data
        get() = context.readingProgressDataStore.data.catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    val progress: Flow<ReadingProgressSnapshot> =
        data.map { preferences ->
            val history = decodeHistory(
                preferences[Keys.HISTORY].orEmpty()
            )
            val today = dateKey()

            ReadingProgressSnapshot(
                dailyGoal = (
                    preferences[Keys.DAILY_GOAL]
                        ?: DEFAULT_DAILY_GOAL
                    ).coerceIn(MIN_GOAL, MAX_GOAL),
                todayVisitedPages = history[today].orEmpty(),
                history = history
            )
        }

    suspend fun setDailyGoal(goal: Int) {
        context.readingProgressDataStore.edit { preferences ->
            preferences[Keys.DAILY_GOAL] = goal.coerceIn(
                MIN_GOAL,
                MAX_GOAL
            )
        }
    }

    /**
     * Records a page once per local calendar day.
     *
     * Revisiting a page does not increase the daily count.
     * Invalid page numbers are ignored.
     */
    suspend fun recordPageVisited(page: Int) {
        if (page !in 1..604) return

        context.readingProgressDataStore.edit { preferences ->
            val history = decodeHistory(
                preferences[Keys.HISTORY].orEmpty()
            ).toMutableMap()

            val today = dateKey()
            val pages = history[today].orEmpty().toMutableSet()

            pages.add(page)
            history[today] = pages

            val oldestDate = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -HISTORY_DAYS)
            }.time

            val oldestKeptKey = dateKey(oldestDate)

            val prunedHistory = history
                .filterKeys { it >= oldestKeptKey }
                .toSortedMap()

            preferences[Keys.HISTORY] = encodeHistory(prunedHistory)
        }
    }

    suspend fun clearHistory() {
        context.readingProgressDataStore.edit { preferences ->
            preferences.remove(Keys.HISTORY)
        }
    }

    private fun encodeHistory(
        history: Map<String, Set<Int>>
    ): String =
        history.toSortedMap().entries.joinToString(";") { (date, pages) ->
            "$date:${pages.sorted().joinToString(",")}"
        }

    private fun decodeHistory(
        raw: String
    ): Map<String, Set<Int>> {
        if (raw.isBlank()) return emptyMap()

        return raw.split(";")
            .mapNotNull { entry ->
                val separator = entry.indexOf(':')
                if (separator != 8) return@mapNotNull null

                val date = entry.substring(0, separator)
                if (!date.all(Char::isDigit)) {
                    return@mapNotNull null
                }

                val pages = entry.substring(separator + 1)
                    .split(",")
                    .mapNotNull { it.toIntOrNull() }
                    .filter { it in 1..604 }
                    .toSet()

                date to pages
            }
            .toMap()
    }

    companion object {
        const val DEFAULT_DAILY_GOAL = 5

        private const val MIN_GOAL = 1
        private const val MAX_GOAL = 100
        private const val HISTORY_DAYS = 30
    }
}
