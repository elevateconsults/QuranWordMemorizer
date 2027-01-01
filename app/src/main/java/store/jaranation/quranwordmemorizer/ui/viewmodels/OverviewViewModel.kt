package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import store.jaranation.quranwordmemorizer.data.local.Bookmark
import store.jaranation.quranwordmemorizer.data.local.Passage
import store.jaranation.quranwordmemorizer.data.local.ReadingDay
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.preferences.ThemeMode
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.learn.ChapterProgress
import store.jaranation.quranwordmemorizer.learn.Knowledge
import store.jaranation.quranwordmemorizer.learn.LessonPlan
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.Srs
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.learn.lemmaKey
import store.jaranation.quranwordmemorizer.notifications.ReminderSwitch
import store.jaranation.quranwordmemorizer.reading.GoalStatus
import store.jaranation.quranwordmemorizer.reading.GoalType
import store.jaranation.quranwordmemorizer.reading.ReadingPlan
import store.jaranation.quranwordmemorizer.reading.ReadingReminders
import store.jaranation.quranwordmemorizer.reading.ReadingRepository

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
    /** The next verses to practise. */
    val verseTitle: String,
    /** The next part of the chapter to study, with how well each word is known. */
    val nextPart: List<Pair<QuranWord, Mark>>,
    val passages: List<PassageRow>
) {
    /** A long chapter is opened first, to choose the verses to sort. */
    val sortRoute get() = (if (settings.chapterTo - settings.chapterFrom + 1 > PassageViewModel.LONG) "passage/" else "sort/") +
        "${settings.chapterSurah}/${settings.chapterFrom}/${settings.chapterTo}"
}

/** A passage kept on Today. */
data class PassageRow(val passage: Passage, val surah: Surah, val page: Int) {
    val verses get() = versesLabel(surah, passage.from, passage.to)
}

fun versesLabel(surah: Surah, from: Int, to: Int) = when {
    from == 1 && to == surah.ayahCount -> "All ${surah.ayahCount} verses"
    from == to -> "Verse $from"
    else -> "Verses $from to $to"
}

/** Everything the Today, Learn and Progress tabs show. */
@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = AppPreferences(application)
    private val study = StudyRepository.create(application)
    private val reading = ReadingRepository.create(application)
    private val quran = QuranDatabase.get(application).dao()
    private val progress = WordDatabase.getDatabase(application).progressDao()
    private val refresh = MutableStateFlow(0)

    val overview: StateFlow<Overview?> =
        combine(
            preferences.settings, QuizPreferences(application).quizSettings, study.cards, reading.days,
            combine(progress.passages(), refresh) { passages, _ -> passages }
        ) { s, q, cards, days, passages ->
            suspend { build(s, q, cards, days, passages) }
        }.mapLatest { it() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val surahs: StateFlow<List<Surah>> = flow { emit(quran.surahs()) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val bookmarks: Flow<List<Bookmark>> = reading.bookmarks

    private val ReviewCard.isCore get() = key == lemmaKey(lemmaId ?: 0) && (lemmaId ?: Int.MAX_VALUE) <= QuranDatabase.CORE_WORDS

    private suspend fun build(s: AppSettings, quiz: QuizSettings, cards: List<ReviewCard>, days: List<ReadingDay>, passages: List<Passage>): Overview {
        val today = LocalDate.now().toEpochDay()
        val started = cards.filter { it.reps > 0 }
        val known = started.count { it.stage >= Srs.KNOWN_STAGE }
        val verses = VerseLesson.nextRange(s.chapterFrom, s.chapterTo, quiz.versesAtOnce, quiz.nextVerse)
        val surahName = quran.surah(s.chapterSurah).name
        val knowledge = Knowledge(cards)
        val parts = LessonPlan.parts(quran.wordsInRange(s.chapterSurah, s.chapterFrom, s.chapterTo))
        val next = parts.getOrNull(LessonPlan.partAt(parts, study.studyPlace(s.chapterSurah))).orEmpty()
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
            nextPart = next.map { it to knowledge.mark(it) },
            passages = passages.map { PassageRow(it, quran.surah(it.surah), quran.pageOf(it.surah, it.from)) }
        )
    }

    /** Picks up a new day when the app returns to the screen after midnight. */
    fun refresh() { refresh.value++ }

    fun setMinutes(minutes: Int) { saving { preferences.setMinutesGoal(minutes) } }
    fun setPages(pages: Int) { saving { preferences.setPagesGoal(pages) } }
    fun startKhatmah(days: Int) {
        saving { preferences.startKhatmah(LocalDate.now().toEpochDay(), days) }
    }
    fun setChapter(surah: Int, from: Int, to: Int, days: Int) {
        saving {
            preferences.setChapter(surah, from, to, days)
            QuizPreferences(getApplication()).updateNextVerse(from)
        }
    }
    fun setNewWords(count: Int) { saving { preferences.setNewWordsPerDay(count) } }
    fun setNewWordsFrom(source: NewWords) { saving { preferences.setNewWordsFrom(source) } }
    fun savePassage(passage: Passage) = changePassages { progress.save(passage) }
    fun deletePassage(id: Int) = changePassages { progress.deletePassage(id) }

    private fun changePassages(change: suspend () -> Unit) {
        saving {
            change()
            ReadingReminders.changed(getApplication())
            ReminderSwitch.refresh(getApplication())
        }
    }

    fun setTheme(mode: ThemeMode) { saving { preferences.setTheme(mode) } }

    suspend fun juzStart(juz: Int): Int = quran.juzStartPage(juz)
}
