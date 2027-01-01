package store.jaranation.quranwordmemorizer.reading

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.local.Bookmark
import store.jaranation.quranwordmemorizer.data.local.ReadPage
import store.jaranation.quranwordmemorizer.data.local.ReadingDay
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import java.time.LocalDate

class ReadingRepository(
    words: WordDatabase,
    private val preferences: AppPreferences,
    private val today: () -> Long = { LocalDate.now().toEpochDay() }
) {
    private val dao = words.progressDao()

    val days: Flow<List<ReadingDay>> = dao.readingDays()
    val bookmarks: Flow<List<Bookmark>> = dao.bookmarks()

    suspend fun record(seconds: Int, finishedPages: Collection<Int>) {
        val day = today()
        finishedPages.forEach { dao.addPage(ReadPage(day, it)) }
        val old = dao.readingDay(day) ?: ReadingDay(day)
        val updated = old.copy(seconds = old.seconds + seconds, pages = dao.pagesOn(day))
        dao.save(updated)
        if (!updated.goalMet && goalStatus().met) dao.save(updated.copy(goalMet = true))
    }

    suspend fun goalStatus(): GoalStatus {
        val s = preferences.settings.first()
        val day = today()
        val log = dao.readingDay(day) ?: ReadingDay(day)
        return when (s.goalType) {
            GoalType.MINUTES -> GoalStatus(s.goalType, log.seconds / 60, s.goalMinutes)
            GoalType.PAGES -> GoalStatus(s.goalType, log.pages, s.goalPages)
            GoalType.FINISH -> {
                val before = dao.distinctPages(s.khatmahStartDay, day)
                val target = ReadingPlan.pagesForToday(QuranDatabase.PAGES, before, day, s.khatmahFinishDay)
                GoalStatus(s.goalType, dao.newPagesToday(s.khatmahStartDay, day), target)
            }
        }
    }

    /** Distinct pages read since the khatmah began. */
    suspend fun khatmahPages(): Int =
        dao.distinctPages(preferences.settings.first().khatmahStartDay, today() + 1)

    suspend fun setBookmark(page: Int, on: Boolean) {
        if (on) dao.addBookmark(Bookmark(page, System.currentTimeMillis())) else dao.removeBookmark(page)
    }

    companion object {
        fun create(context: Context) =
            ReadingRepository(WordDatabase.getDatabase(context), AppPreferences(context))
    }
}
