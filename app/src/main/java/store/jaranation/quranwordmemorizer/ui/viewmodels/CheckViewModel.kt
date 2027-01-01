package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.quran.Lemma
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.StudyRepository

data class CheckState(
    val words: List<Lemma> = emptyList(),
    val missed: Set<Int> = emptySet(),
    val revealed: Boolean = false,
    /** Words looked at so far, and how many there are in all. */
    val seen: Int = 0,
    val total: Int = 0,
    val known: Int = 0,
    val missedInAll: Int = 0,
    val loading: Boolean = true
) {
    val finished get() = !loading && words.isEmpty()
}

/** Looks through the core words a page at a time, and clears the ones already known. */
class CheckViewModel(application: Application) : AndroidViewModel(application) {
    private val quran = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private val preferences = AppPreferences(application)
    private var pages: List<List<Lemma>> = emptyList()
    private val _state = MutableStateFlow(CheckState())
    val state: StateFlow<CheckState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val done = preferences.settings.first().coreChecked
            val left = study.coreNotKnown().filter { it.id > done }
            pages = left.chunked(PAGE)
            _state.value = CheckState(pages.firstOrNull().orEmpty(), total = left.size, loading = false)
        }
    }

    fun reveal() { _state.value = _state.value.copy(revealed = true) }

    /** After the meanings are shown, tapping a word marks it as missed. */
    fun toggle(word: Lemma) {
        val s = _state.value
        if (s.revealed) _state.value = s.copy(missed = if (word.id in s.missed) s.missed - word.id else s.missed + word.id)
    }

    fun next() {
        val s = _state.value
        if (!s.revealed) return
        val (missed, known) = s.words.partition { it.id in s.missed }
        pages = pages.drop(1)
        _state.value = s.copy(
            words = pages.firstOrNull().orEmpty(), missed = emptySet(), revealed = false, seen = s.seen + s.words.size,
            known = s.known + known.size, missedInAll = s.missedInAll + missed.size
        )
        saving {
            study.saveCheck(known, missed)
            preferences.setCoreChecked(s.words.last().id, done = pages.isEmpty())
        }
    }

    companion object { const val PAGE = 8 }
}
