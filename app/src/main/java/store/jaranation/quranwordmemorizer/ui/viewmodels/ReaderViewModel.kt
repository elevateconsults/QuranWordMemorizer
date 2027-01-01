package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.data.preferences.ReaderMode
import store.jaranation.quranwordmemorizer.data.preferences.Translation
import store.jaranation.quranwordmemorizer.data.quran.Ayah
import store.jaranation.quranwordmemorizer.data.quran.Lemma
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.statusOf
import store.jaranation.quranwordmemorizer.reading.ReadingRepository
import store.jaranation.quranwordmemorizer.reading.ReadingTracker

data class Verse(val ayah: Ayah, val words: List<QuranWord>) {
    val startsSurah: Boolean get() = ayah.number == 1
}
data class PageSection(val surah: Surah, val verses: List<Verse>, val basmalah: String?)
/** A word opened from a page or a list. With [asBaseWord] it is about the base word, not the word as written in the verse. */
data class WordDetail(
    val word: QuranWord, val lemma: Lemma, val reference: String, val card: ReviewCard?, val asBaseWord: Boolean = false
) {
    val mark get() = statusOf(card)
}

class ReaderViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = AppPreferences(application)
    private val quran = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private val reading = ReadingRepository.create(application)
    private val tracker = ReadingTracker()

    // Outlives the screen just long enough to save the last seconds of reading.
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settings: StateFlow<AppSettings?> =
        preferences.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val bookmarked: StateFlow<Set<Int>> = reading.bookmarks.map { list -> list.map { it.page }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private var surahs: Map<Int, Surah> = emptyMap()
    private var basmalah = ""

    suspend fun page(page: Int): List<PageSection> {
        if (surahs.isEmpty()) {
            // Taken from verse 1:1, never typed by hand, so it is exactly the printed text.
            basmalah = quran.wordsOnPage(1).filter { it.ayah == 1 }.joinToString(" ") { it.text }
            surahs = quran.surahs().associateBy { it.id }
        }
        val words = quran.wordsOnPage(page).groupBy { it.surah to it.ayah }
        return quran.ayahsOnPage(page)
            .map { a -> Verse(a, words.getValue(a.surah to a.number)) }
            .groupBy { it.ayah.surah }
            .map { (id, verses) ->
                val surah = surahs.getValue(id)
                // In Al-Fatihah the basmalah is verse 1 itself.
                PageSection(surah, verses, basmalah.takeIf { surah.hasBasmalah && id != 1 && verses.first().startsSurah })
            }
    }

    suspend fun detail(word: QuranWord) = WordDetail(
        word, quran.lemma(word.lemmaId),
        "${surahs[word.surah]?.name ?: quran.surah(word.surah).name} ${word.surah}:${word.ayah}",
        study.knowledge().card(word)
    )

    suspend fun mark(d: WordDetail, mark: Mark) = study.mark(d.word, mark)
    suspend fun remove(d: WordDetail) { d.card?.let { study.remove(it.key) } }

    fun showPage(page: Int) {
        tracker.show(page)
        saving { preferences.setLastPage(page) }
    }

    fun touch() = tracker.touch()

    /** Runs while the reader is in the foreground; cancelled when it leaves. */
    suspend fun track() {
        var seconds = 0
        val pages = mutableListOf<Int>()
        try {
            while (kotlin.coroutines.coroutineContext.isActive) {
                delay(1000)
                val tick = tracker.tick()
                if (tick.counts) seconds++
                tick.finishedPage?.let { pages += it }
                if (seconds >= 10 || pages.isNotEmpty()) {
                    val (s, p) = seconds to pages.toList()
                    seconds = 0
                    pages.clear()
                    saveScope.launch { reading.record(s, p) }.join()
                }
            }
        } finally {
            val (s, p) = seconds to pages.toList()
            if (s > 0 || p.isNotEmpty()) saveScope.launch { reading.record(s, p) }
        }
    }

    fun setMode(mode: ReaderMode) { saving { preferences.setReaderMode(mode) } }
    fun setTranslation(translation: Translation) { saving { preferences.setTranslation(translation) } }
    fun resize(by: Int) {
        saving { settings.value?.let { preferences.setArabicSize(it.arabicSize + by) } }
    }
    fun toggleBookmark(page: Int) {
        saving { reading.setBookmark(page, page !in bookmarked.value) }
    }
}
