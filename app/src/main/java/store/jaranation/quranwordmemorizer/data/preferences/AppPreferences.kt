package store.jaranation.quranwordmemorizer.data.preferences

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.reading.GoalType

private val Context.appStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ReaderMode { ARABIC, BOTH, TRANSLATION }
enum class Translation(val label: String) { ROWWAD("Rowwad"), ITANI("Itani") }

/** Which words to introduce next. */
enum class NewWords { CORE, CHAPTER }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val readerMode: ReaderMode = ReaderMode.ARABIC,
    val translation: Translation = Translation.ROWWAD,
    val arabicSize: Int = 32,
    val lastPage: Int = 1,
    val goalType: GoalType = GoalType.MINUTES,
    val goalMinutes: Int = 10,
    val goalPages: Int = 2,
    val goalSince: Long = 0,
    val khatmahStartDay: Long = 0,
    val khatmahFinishDay: Long = 0,
    val newWordsPerDay: Int = 10,
    val newWordsFrom: NewWords = NewWords.CORE,
    val chapterSurah: Int = 93, // Ad-Duha
    val chapterFrom: Int = 1,
    val chapterTo: Int = 11,
    val chapterDays: Int = 7,
    val chapterStartDay: Long = 0,
    /** How far the quick check of the core words has got: the last base word seen. */
    val coreChecked: Int = 0,
    val coreCheckDone: Boolean = false
)

class AppPreferences(private val context: Context) {
    private object K {
        val THEME = stringPreferencesKey("theme")
        val MODE = stringPreferencesKey("reader_mode")
        val TRANSLATION = stringPreferencesKey("translation")
        val SIZE = intPreferencesKey("arabic_size")
        val LAST_PAGE = intPreferencesKey("last_page")
        val GOAL_TYPE = stringPreferencesKey("goal_type")
        val MINUTES = intPreferencesKey("goal_minutes")
        val PAGES = intPreferencesKey("goal_pages")
        val SINCE = longPreferencesKey("goal_since")
        val KHATMAH_START = longPreferencesKey("khatmah_start")
        val KHATMAH_FINISH = longPreferencesKey("khatmah_finish")
        val NEW_WORDS = intPreferencesKey("new_words")
        val NEW_FROM = stringPreferencesKey("new_words_from")
        val SURAH = intPreferencesKey("chapter_surah")
        val FROM = intPreferencesKey("chapter_from")
        val TO = intPreferencesKey("chapter_to")
        val DAYS = intPreferencesKey("chapter_days")
        val START = longPreferencesKey("chapter_start")
        val CHECKED = intPreferencesKey("core_checked")
        val CHECK_DONE = booleanPreferencesKey("core_check_done")
    }

    private fun today() = LocalDate.now().toEpochDay()

    val settings: Flow<AppSettings> = context.appStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            theme = p[K.THEME].toEnum(d.theme),
            readerMode = p[K.MODE].toEnum(d.readerMode),
            translation = p[K.TRANSLATION].toEnum(d.translation),
            arabicSize = p[K.SIZE] ?: d.arabicSize,
            lastPage = p[K.LAST_PAGE] ?: d.lastPage,
            goalType = p[K.GOAL_TYPE].toEnum(d.goalType),
            goalMinutes = p[K.MINUTES] ?: d.goalMinutes,
            goalPages = p[K.PAGES] ?: d.goalPages,
            goalSince = p[K.SINCE] ?: today(),
            khatmahStartDay = p[K.KHATMAH_START] ?: 0,
            khatmahFinishDay = p[K.KHATMAH_FINISH] ?: 0,
            newWordsPerDay = p[K.NEW_WORDS] ?: d.newWordsPerDay,
            newWordsFrom = p[K.NEW_FROM].toEnum(d.newWordsFrom),
            chapterSurah = p[K.SURAH] ?: d.chapterSurah,
            chapterFrom = p[K.FROM] ?: d.chapterFrom,
            chapterTo = p[K.TO] ?: d.chapterTo,
            chapterDays = p[K.DAYS] ?: d.chapterDays,
            chapterStartDay = p[K.START] ?: today(),
            coreChecked = p[K.CHECKED] ?: 0,
            coreCheckDone = p[K.CHECK_DONE] ?: false
        )
    }

    private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
        enumValues<T>().firstOrNull { it.name == this } ?: default

    /** Fixes the first-use dates, so "a week at this goal" counts from a real day. */
    suspend fun markFirstUse() = context.appStore.edit {
        if (it[K.SINCE] == null) it[K.SINCE] = today()
        if (it[K.START] == null) it[K.START] = today()
    }

    suspend fun setTheme(mode: ThemeMode) = context.appStore.edit { it[K.THEME] = mode.name }
    suspend fun setReaderMode(mode: ReaderMode) = context.appStore.edit { it[K.MODE] = mode.name }
    suspend fun setTranslation(translation: Translation) = context.appStore.edit { it[K.TRANSLATION] = translation.name }
    suspend fun setArabicSize(size: Int) = context.appStore.edit { it[K.SIZE] = size.coerceIn(20, 44) }
    suspend fun setLastPage(page: Int) = context.appStore.edit { it[K.LAST_PAGE] = page }
    suspend fun setNewWordsPerDay(count: Int) = context.appStore.edit { it[K.NEW_WORDS] = count.coerceIn(1, 20) }

    suspend fun setNewWordsFrom(source: NewWords) = context.appStore.edit { it[K.NEW_FROM] = source.name }

    /** Past the last core word the check is done, and starts again from the top next time. */
    suspend fun setCoreChecked(lemmaId: Int, done: Boolean) = context.appStore.edit {
        it[K.CHECKED] = if (done) 0 else lemmaId
        if (done) it[K.CHECK_DONE] = true
    }

    suspend fun setMinutesGoal(minutes: Int) = context.appStore.edit {
        it[K.GOAL_TYPE] = GoalType.MINUTES.name
        it[K.MINUTES] = minutes
        it[K.SINCE] = today()
    }

    suspend fun setPagesGoal(pages: Int) = context.appStore.edit {
        it[K.GOAL_TYPE] = GoalType.PAGES.name
        it[K.PAGES] = pages
        it[K.SINCE] = today()
    }

    suspend fun startKhatmah(startDay: Long, days: Int) = context.appStore.edit {
        it[K.GOAL_TYPE] = GoalType.FINISH.name
        it[K.KHATMAH_START] = startDay
        it[K.KHATMAH_FINISH] = startDay + days - 1
        it[K.SINCE] = today()
    }

    suspend fun setChapter(surah: Int, from: Int, to: Int, days: Int) = context.appStore.edit {
        it[K.SURAH] = surah
        it[K.FROM] = from
        it[K.TO] = to
        it[K.DAYS] = days
        it[K.START] = today()
    }
}
