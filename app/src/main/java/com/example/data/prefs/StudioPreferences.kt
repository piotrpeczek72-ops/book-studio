package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.StudioThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "book_studio_prefs"
)

data class StudioSettings(
    val themeMode: StudioThemeMode = StudioThemeMode.DARK,
    val bookTitle: String = "",
    val bookAuthor: String = "",
    val bookWordGoal: Int = 50000,
    val dailyWordGoal: Int = 500,
    val dailyWordsWritten: Int = 0,
    val dailyDateKey: String = todayDateKey(),
    val editorFontSizeSp: Float = 17f,
    val lastSavedAt: Long = 0L,
    val activeBookId: String? = null,
    val legacyMetaMigrated: Boolean = false
)

fun todayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

class StudioPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BOOK_TITLE = stringPreferencesKey("book_title")
        val BOOK_AUTHOR = stringPreferencesKey("book_author")
        val BOOK_WORD_GOAL = intPreferencesKey("book_word_goal")
        val DAILY_WORD_GOAL = intPreferencesKey("daily_word_goal")
        val DAILY_WORDS_WRITTEN = intPreferencesKey("daily_words_written")
        val DAILY_DATE_KEY = stringPreferencesKey("daily_date_key")
        val EDITOR_FONT_SIZE = floatPreferencesKey("editor_font_size")
        val LAST_SAVED_AT = longPreferencesKey("last_saved_at")
        val ACTIVE_BOOK_ID = stringPreferencesKey("active_book_id")
        val LEGACY_META_MIGRATED = androidx.datastore.preferences.core.booleanPreferencesKey("legacy_meta_migrated")
    }

    val settings: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val today = todayDateKey()
        val storedDate = prefs[Keys.DAILY_DATE_KEY] ?: today
        val dailyWords = if (storedDate == today) prefs[Keys.DAILY_WORDS_WRITTEN] ?: 0 else 0
        val mode = prefs[Keys.THEME_MODE]?.let { key ->
            StudioThemeMode.entries.firstOrNull { it.name == key }
        } ?: StudioThemeMode.DARK
        StudioSettings(
            themeMode = mode,
            bookTitle = prefs[Keys.BOOK_TITLE] ?: "",
            bookAuthor = prefs[Keys.BOOK_AUTHOR] ?: "",
            bookWordGoal = (prefs[Keys.BOOK_WORD_GOAL] ?: 50000).coerceAtLeast(100),
            dailyWordGoal = (prefs[Keys.DAILY_WORD_GOAL] ?: 500).coerceAtLeast(50),
            dailyWordsWritten = dailyWords.coerceAtLeast(0),
            dailyDateKey = today,
            editorFontSizeSp = (prefs[Keys.EDITOR_FONT_SIZE] ?: 17f).coerceIn(14f, 24f),
            lastSavedAt = prefs[Keys.LAST_SAVED_AT] ?: 0L,
            activeBookId = prefs[Keys.ACTIVE_BOOK_ID],
            legacyMetaMigrated = prefs[Keys.LEGACY_META_MIGRATED] ?: false
        )
    }

    suspend fun setThemeMode(mode: StudioThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setActiveBookId(bookId: String?) {
        context.studioDataStore.edit { prefs ->
            if (bookId == null) prefs.remove(Keys.ACTIVE_BOOK_ID)
            else prefs[Keys.ACTIVE_BOOK_ID] = bookId
        }
    }

    suspend fun markLegacyMetaMigrated() {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.LEGACY_META_MIGRATED] = true
        }
    }

    suspend fun updateBookMeta(title: String, author: String, wordGoal: Int, dailyGoal: Int) {
        context.studioDataStore.edit {
            it[Keys.BOOK_TITLE] = title.trim()
            it[Keys.BOOK_AUTHOR] = author.trim()
            it[Keys.BOOK_WORD_GOAL] = wordGoal.coerceAtLeast(100)
            it[Keys.DAILY_WORD_GOAL] = dailyGoal.coerceAtLeast(50)
            it[Keys.LAST_SAVED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setEditorFontSize(sizeSp: Float) {
        context.studioDataStore.edit {
            it[Keys.EDITOR_FONT_SIZE] = sizeSp.coerceIn(14f, 24f)
        }
    }

    suspend fun recordWordsDelta(delta: Int) {
        if (delta == 0) return
        val today = todayDateKey()
        context.studioDataStore.edit { prefs ->
            val current = if (prefs[Keys.DAILY_DATE_KEY] == today) {
                prefs[Keys.DAILY_WORDS_WRITTEN] ?: 0
            } else {
                0
            }
            prefs[Keys.DAILY_DATE_KEY] = today
            prefs[Keys.DAILY_WORDS_WRITTEN] = (current + delta).coerceAtLeast(0)
            prefs[Keys.LAST_SAVED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun resetDailyWords() {
        val today = todayDateKey()
        context.studioDataStore.edit { prefs ->
            prefs[Keys.DAILY_DATE_KEY] = today
            prefs[Keys.DAILY_WORDS_WRITTEN] = 0
        }
    }

    suspend fun touchLastSaved() {
        context.studioDataStore.edit {
            it[Keys.LAST_SAVED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun clearBookData() {
        context.studioDataStore.edit { prefs ->
            prefs.remove(Keys.BOOK_TITLE)
            prefs.remove(Keys.BOOK_AUTHOR)
            prefs.remove(Keys.BOOK_WORD_GOAL)
            prefs.remove(Keys.DAILY_WORD_GOAL)
            prefs.remove(Keys.DAILY_WORDS_WRITTEN)
            prefs.remove(Keys.DAILY_DATE_KEY)
            prefs.remove(Keys.LAST_SAVED_AT)
            prefs.remove(Keys.ACTIVE_BOOK_ID)
        }
    }
}
