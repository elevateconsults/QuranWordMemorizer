package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.local.Bookmark
import store.jaranation.quranwordmemorizer.data.local.ReadingDay
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.preferences.ThemeMode
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.learn.ChapterProgress
import store.jaranation.quranwordmemorizer.learn.Srs
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.reading.GoalStatus
import store.jaranation.quranwordmemorizer.reading.GoalType
import store.jaranation.quranwordmemorizer.reading.ReadingPlan
import store.jaranation.quranwordmemorizer.reading.ReadingRepository
import java.time.LocalDate

data class Overview(
    val settings: AppSettings,
    val today: Long,
    val goal: GoalStatus,
    val streak: Int,
    val nextMinutes: Int?,
    val khatmahPages: Int,
    val dueWords: Int,
    val newWords: Int,
    val chapter: ChapterProgress,
    val learning: Int,
    val known: Int,
    val coverage: Double,
    val hardest: List<ReviewCard>,
    val days: List<ReadingDay>,
    val coreKnown: Int,
    val coreStarted: Int,
    /** The next verses to practise, and how they begin. */
    val verseTitle: String,
    val verseText: String
)

/** Everything the Today, Learn and Progress tabs show. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = AppPreferences(application)
    private val study = StudyRepository.create(application)
    private val reading = ReadingRepository.create(application)
    private val quran = QuranDatabase.get(application).dao()
    private val refresh = MutableStateFlow(0)

    val overview: StateFlow<Overview?> =
        combine(preferences.settings, QuizPreferences(application).quizSettings, study.cards, reading.days, refresh) { s, q, cards, days, _ ->
            suspend { build(s, q, cards, days) }
        }.mapLatest { it() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val surahs: StateFlow<List<Surah>> = flow { emit(quran.surahs()) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val bookmarks: Flow<List<Bookmark>> = reading.bookmarks

    private val ReviewCard.isCore get() = (lemmaId ?: Int.MAX_VALUE) <= QuranDatabase.CORE_WORDS

    private suspend fun build(s: AppSettings, quiz: QuizSettings, cards: List<ReviewCard>, days: List<ReadingDay>): Overview {
        val today = LocalDate.now().toEpochDay()
        val started = cards.filter { it.reps > 0 }
        val known = started.count { it.stage >= Srs.KNOWN_STAGE }
        val verses = VerseLesson.nextRange(s.chapterFrom, s.chapterTo, quiz.versesAtOnce, quiz.nextVerse)
        val surahName = quran.surah(s.chapterSurah).name
        return Overview(
            settings = s,
            today = today,
            goal = reading.goalStatus(),
            streak = ReadingPlan.streak(days, today),
            nextMinutes = if (s.goalType == GoalType.MINUTES) {
                ReadingPlan.nextStep(s.goalMinutes, s.goalSince, days, today)
            } else null,
            khatmahPages = reading.khatmahPages(),
            dueWords = study.dueCount(),
            newWords = study.newCount(),
            chapter = study.chapterProgress(),
            learning = started.size - known,
            known = known,
            coverage = study.quranCoverage(),
            hardest = started.filter { it.lapses >= 2 }.sortedByDescending { it.lapses }.take(5),
            days = days,
            coreKnown = started.count { it.isCore && it.stage >= Srs.KNOWN_STAGE },
            coreStarted = started.count { it.isCore },
            verseTitle = surahName + if (verses.first == verses.last) " ${verses.first}" else " ${verses.first} to ${verses.last}",
            verseText = quran.wordsInRange(s.chapterSurah, verses.first, verses.first).joinToString(" ") { it.text }
        )
    }

    /** Picks up a new day when the app returns to the screen after midnight. */
    fun refresh() { refresh.value++ }

    fun setMinutes(minutes: Int) { viewModelScope.launch { preferences.setMinutesGoal(minutes) } }
    fun setPages(pages: Int) { viewModelScope.launch { preferences.setPagesGoal(pages) } }
    fun startKhatmah(days: Int) {
        viewModelScope.launch { preferences.startKhatmah(LocalDate.now().toEpochDay(), days) }
    }
    fun setChapter(surah: Int, from: Int, to: Int, days: Int) {
        viewModelScope.launch { 
            preferences.setChapter(surah, from, to, days)
            QuizPreferences(getApplication()).updateNextVerse(from)
        }
    }
    fun setNewWords(count: Int) { viewModelScope.launch { preferences.setNewWordsPerDay(count) } }
    fun setNewWordsFrom(source: NewWords) { viewModelScope.launch { preferences.setNewWordsFrom(source) } }
    fun setTheme(mode: ThemeMode) { viewModelScope.launch { preferences.setTheme(mode) } }

    suspend fun juzStart(juz: Int): Int = quran.juzStartPage(juz)
}
