package store.jaranation.quranwordmemorizer

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.material3.Surface
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import store.jaranation.quranwordmemorizer.data.local.Passage
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.searchKey
import store.jaranation.quranwordmemorizer.learn.Introduction
import store.jaranation.quranwordmemorizer.learn.Knowledge
import store.jaranation.quranwordmemorizer.learn.LessonPlan
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.RecallSession.Outcome
import store.jaranation.quranwordmemorizer.learn.Step
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.learn.WordFinder
import store.jaranation.quranwordmemorizer.learn.cardKey
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.notifications.ReminderSwitch
import store.jaranation.quranwordmemorizer.quiz.Answers
import store.jaranation.quranwordmemorizer.quiz.Answers.normalise
import store.jaranation.quranwordmemorizer.quiz.QuizManager
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler
import store.jaranation.quranwordmemorizer.quiz.QuizWorker
import store.jaranation.quranwordmemorizer.quiz.VerseWorker
import store.jaranation.quranwordmemorizer.reading.ReadingReminders
import store.jaranation.quranwordmemorizer.reading.ReadingRepository
import store.jaranation.quranwordmemorizer.ui.screens.WordSheet
import store.jaranation.quranwordmemorizer.ui.theme.QuranWordMemorizerTheme
import store.jaranation.quranwordmemorizer.ui.viewmodels.WordDetail

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataTest {
    @Config(qualifiers = "w400dp-h900dp-night-xhdpi")
    @Test fun wordDetailsAreDrawn() = runBlocking<Unit> {
        val word = quran.dao().wordsOnPage(2).first { it.ayah == 2 && it.position == 7 }
        val lemma = quran.dao().lemma(word.lemmaId)
        val card = study().cardFor(word).copy(reps = 1, stage = 1)
        for (inPractice in listOf(false, true)) captureRoboImage("build/screenshots/word-details-${if (inPractice) "learning" else "new"}.png") {
            QuranWordMemorizerTheme {
                Surface { WordSheet(WordDetail(word, lemma, "Al-Baqarah 2:2", card.takeIf { inPractice }), {}, {}, {}) }
            }
        }
    }

    private val context: Application = ApplicationProvider.getApplicationContext()
    private lateinit var words: WordDatabase
    private lateinit var quran: QuranDatabase
    private var today = 20_000L

    @get:Rule val migrations = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), WordDatabase::class.java
    )

    @Before fun setUp() {
        words = Room.inMemoryDatabaseBuilder(context, WordDatabase::class.java).allowMainThreadQueries().build()
        quran = Room.databaseBuilder(context, QuranDatabase::class.java, "test-quran.db")
            .createFromAsset("quran.db").allowMainThreadQueries().build()
        runBlocking {
            AppPreferences(context).apply {
                setNewWordsPerDay(5)
                setNewWordsFrom(NewWords.CHAPTER)
                setChapter(1, 1, 7, 7)
            }
        }
    }

    @After fun tearDown() { words.close(); quran.close() }

    private fun study() = StudyRepository(words, quran, AppPreferences(context), { today }, { 0L })

    @Test fun quranContentIsComplete() = runBlocking<Unit> {
        val dao = quran.dao()
        val surahs = dao.surahs()
        assertEquals(114, surahs.size)
        assertEquals(6236, surahs.sumOf { it.ayahCount })
        var total = 0
        var previous = 0
        for (page in 1..604) {
            val onPage = dao.wordsOnPage(page)
            val ayahs = dao.ayahsOnPage(page)
            assertEquals("page $page", onPage.map { it.surah to it.ayah }.distinct(), ayahs.map { it.surah to it.number })
            assertTrue(onPage.all { it.id > previous && it.text.isNotBlank() && it.meaning.isNotBlank() })
            assertTrue(ayahs.all { it.rowwad.isNotBlank() && it.itani.isNotBlank() })
            // Every footnote number in the verse has its note, and no note is left over.
            val number = Regex("""\[(\d+)]""")
            ayahs.forEach { a ->
                val used = number.findAll(a.rowwad).map { it.groupValues[1] }.toSet()
                val given = a.rowwadNotes.lines().mapNotNull { number.matchAt(it, 0)?.groupValues?.get(1) }.toSet()
                assertEquals("${a.surah}:${a.number}", used, given)
            }
            previous = onPage.last().id
            total += onPage.size
        }
        assertEquals(QuranDatabase.WORDS, total)
        assertEquals(listOf("In (the) name", "(of) Allah", "the Most Gracious", "the Most Merciful"),
            dao.wordsOnPage(1).filter { it.ayah == 1 }.map { it.meaning })
        assertEquals(582, dao.juzStartPage(30))
    }

    @Test fun phonesWithTheOldQuranFileGetTheNewOne() = runBlocking<Unit> {
        val file = context.getDatabasePath("quran.db").apply { parentFile!!.mkdirs(); delete() }
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL("CREATE TABLE ayah (id INTEGER NOT NULL PRIMARY KEY, translation TEXT NOT NULL)")
            it.version = 1
        }
        val updated = QuranDatabase.build(context)
        assertEquals("In the name of Allah, the Most Compassionate, the Most Merciful.",
            updated.dao().ayahsOnPage(1).first().rowwad)
        updated.close()
    }

    @Test fun upgradeKeepsTheUsersWords() {
        migrations.createDatabase("upgrade.db", 1).use {
            it.execSQL("INSERT INTO word_bank (arabic_word, english_meaning, source) VALUES ('سلام', 'my word', 'user')")
        }
        migrations.runMigrationsAndValidate("upgrade.db", 4, true, WordDatabase.MIGRATION_1_2, WordDatabase.MIGRATION_2_3, WordDatabase.MIGRATION_3_4).use {
            it.query("SELECT english_meaning FROM word_bank").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("my word", c.getString(0))
            }
        }
    }

    @Test fun upgradeFromOnePointThreeKeepsProgress() = runBlocking<Unit> {
        migrations.createDatabase("upgrade3.db", 3).use {
            it.execSQL("INSERT INTO review_card (card_key, lemma_id, arabic, meaning, transliteration, root, reference, stage, due_day, reps, lapses, " +
                "introduced_day, last_reviewed_at) VALUES ('lemma:2', 2, 'x', 'Allah', '', '', '', 5, 20100, 7, 1, 19990, 5)")
            it.execSQL("INSERT INTO reading_day (day, seconds, pages, goal_met) VALUES (19999, 700, 3, 1)")
        }
        migrations.runMigrationsAndValidate("upgrade3.db", 4, true, WordDatabase.MIGRATION_3_4).close()
        val db = Room.databaseBuilder(context, WordDatabase::class.java, "upgrade3.db").allowMainThreadQueries().build()
        val card = db.progressDao().cards().first().single()
        assertTrue(card.stage == 5 && card.reps == 7 && card.dueDay == 20100L && card.lapses == 1 && card.wordId == null)
        assertEquals(700, db.progressDao().readingDays().first().single().seconds)
        assertEquals(Passage.STARTERS, db.progressDao().passages().first())
        db.close()
    }

    /** Words learned in 1.3 by their base word still count, but only where a verse has them without anything joined. */
    @Test fun knowingABaseWordIsNotKnowingItsJoinedForms() = runBlocking<Unit> {
        val study = study()
        val duha = quran.dao().wordsInRange(93, 1, 11)
        val night = duha.first { it.ayah == 2 && it.position == 1 } // and the night
        study.markBase(night.lemmaId, Mark.KNOWN)
        val knowledge = study.knowledge()
        assertEquals(Mark.NEW, knowledge.mark(night))
        assertEquals(Mark.UNSURE, knowledge.guess(night)) // familiar inside, so the app guesses "not sure"
        assertEquals(listOf("and", "the"), night.partList.filter { it.joined }.map { it.meaning })
        val whole = duha.first { it.plain }
        study.markBase(whole.lemmaId, Mark.KNOWN)
        assertEquals(Mark.KNOWN, study.knowledge().mark(whole))
    }

    @Test fun joinedPartsAlwaysAddUpToTheWord() = runBlocking<Unit> {
        var joined = 0
        for (page in 1..604) for (w in quran.dao().wordsOnPage(page)) {
            val parts = w.partList
            if (parts.isEmpty()) continue
            joined++
            assertEquals("${w.surah}:${w.ayah} ${w.text}", w.text.length, parts.sumOf { it.length })
            assertTrue("${w.surah}:${w.ayah} ${w.text}", parts.all { (it.length > 0 || it.key == "i_me") && it.meaning.isNotBlank() && it.text.isNotBlank() } && parts.any { it.joined })
        }
        assertTrue("$joined", joined > 40_000)
        val letters = quran.dao().joinedLetters()
        assertEquals(24, letters.size)
        letters.forEach { l ->
            val words = quran.dao().words(l.exampleIds)
            assertTrue(l.meaning, words.size >= 3 && words.all { w -> w.partList.any { it.key == l.key } })
        }
    }

    @Test fun sortingSavesEveryWordAndOnlyUnknownOnesComeOften() = runBlocking<Unit> {
        val study = study()
        val all = quran.dao().wordsInRange(93, 1, 11).distinctBy { it.cardKey }
        assertFalse(study.passageProgress(93, 1, 11).sorted)
        study.markAll(all.mapIndexed { i, w -> w to if (i < 5) Mark.NEW else if (i < 10) Mark.UNSURE else Mark.KNOWN }.toMap())
        val p = study.passageProgress(93, 1, 11)
        assertTrue(p.sorted && p.words == all.size && p.known == all.size - 10 && p.met == all.size - 5)
        // Unsure words are due now, known ones much later.
        assertEquals(all.subList(5, 10).map { it.cardKey }.toSet(), study.dueCards().map { it.key }.toSet())
        // Changing your mind works in every direction.
        for (mark in listOf(Mark.NEW, Mark.KNOWN, Mark.UNSURE, Mark.NEW)) {
            study.mark(all[20], mark)
            assertEquals(mark, study.knowledge().mark(all[20]))
        }
    }

    @Test fun aNewWordIsIntroducedWithItsVerseAndRoot() = runBlocking<Unit> {
        val word = quran.dao().wordsInRange(93, 3, 3)[1] // has forsaken you
        val intro = Introduction.of(quran.dao(), study().cardFor(word))
        assertTrue(intro.asWritten && intro.verse!!.whole && intro.verse!!.word.id == word.id)
        assertTrue(intro.others.isNotEmpty() && intro.others.none { it.word.surah == 93 && it.word.ayah == 3 })
        for (o in intro.others) assertEquals(intro.lemma!!.root, quran.dao().lemma(o.word.lemmaId).root)
        // Every core word has a page, and long verses are cut short around the word.
        quran.dao().coreLemmas().forEach { l ->
            val page = Introduction.of(quran.dao(), study().baseCard(l))
            for (e in page.others + page.verse!!) assertTrue(l.meaning, e.words.size <= 14 && e.word in e.words)
        }
    }

    @Test fun lessonsMeetBeforeAskingAndEndWithTheWholeVerse() = runBlocking<Unit> {
        val study = study()
        val dao = quran.dao()
        for ((surah, from, to) in listOf(Triple(93, 1, 11), Triple(67, 1, 30), Triple(2, 285, 286), Triple(18, 1, 110), Triple(2, 282, 282))) {
            val words = dao.wordsInRange(surah, from, to)
            val parts = LessonPlan.parts(words)
            assertEquals(words, parts.flatten())
            assertTrue("$surah", parts.all { it.size <= 14 })
            parts.forEach { part ->
                val sizes = part.map { it.ayah }.distinct().associateWith { dao.ayah(surah, it).wordCount }
                val steps = LessonPlan.steps(part, study.knowledge(), sizes)
                val met = mutableSetOf<String>()
                steps.forEach { s -> if (s is Step.Meet) met += s.word.cardKey else assertTrue(s.words.all { it.cardKey in met }) }
                assertTrue(steps.last() is Step.Whole)
                assertEquals(part, steps.filterIsInstance<Step.Whole>().flatMap { it.words })
            }
        }
        // With every word known, only whole verses are left.
        val verse = dao.wordsInRange(93, 3, 3)
        study.markAll(verse.associateWith { Mark.KNOWN })
        assertEquals(1, LessonPlan.steps(verse, study.knowledge(), mapOf(3 to verse.size)).size)
    }

    @Test fun wordsNeverMetAreNeverAskedAbout() = runBlocking<Unit> {
        val study = study()
        val manager = QuizManager(quran, study)
        for (source in QuizSource.entries) {
            assertTrue(manager.questions(source, 50, introduce = false).isEmpty())
            assertTrue(manager.questions(source, 50).all { it.introduces && it.options.isEmpty() })
        }
        val word = quran.dao().wordsInRange(93, 3, 3)[1]
        study.meet(word)
        val q = manager.questions(QuizSource.PRACTICE, 50, introduce = false).single()
        assertTrue(q.card.key == word.cardKey && q.options.size == 3)
        // An answer to a word that was never met is not recorded.
        study.recordAnswer("lemma:9", false)
        assertNull(study.card("lemma:9"))
    }

    @Test fun fiveNewWordsADayButEveryFamiliarWordKeepsComing() = runBlocking<Unit> {
        val study = study()
        val all = quran.dao().coreLemmas()
        all.take(40).forEach { study.markBase(it.id, Mark.KNOWN) }
        all.drop(40).take(12).forEach { study.addBase(it.id) } // saved, and new
        val questions = QuizManager(quran, study).questions(QuizSource.PRACTICE, 100)
        assertEquals(5, questions.count { it.introduces })
        assertEquals(40, questions.count { !it.introduces })
        // Nothing is due, and the familiar ones can still be practised, without more new words.
        assertEquals(0, study.dueCount())
        val extra = study.buildExtraSession()
        assertTrue(extra.size == 20 && extra.all { it.met })
    }

    @Test fun theQuickCheckClearsKnownCoreWords() = runBlocking<Unit> {
        val study = study()
        AppPreferences(context).setNewWordsFrom(NewWords.CORE)
        val core = study.coreNotKnown()
        assertEquals(333, core.size)
        study.saveCheck(core.take(300), core.drop(300).take(8))
        assertEquals(33, study.coreNotKnown().size)
        assertEquals(0, study.dueCount()) // known words don't all come back at once
        assertEquals(core.drop(300).take(5).map { it.id }, study.buildSession().map { it.lemmaId })
    }

    @Test fun coreWordsMakeUpThreeQuartersOfTheQuran() = runBlocking<Unit> {
        val core = quran.dao().coreLemmas()
        assertEquals(333, core.size)
        assertTrue(core.all { it.meaning.isNotBlank() && it.text.isNotBlank() })
        assertTrue(core.sumOf { it.frequency } >= QuranDatabase.WORDS * 0.75)
        // Every one of them can be asked about with clearly different answers.
        val study = study()
        core.forEach { study.markBase(it.id, Mark.UNSURE) }
        val questions = QuizManager(quran, study).questions(QuizSource.CORE, 333, introduce = false)
        assertEquals(333, questions.map { it.card.key }.toSet().size)
        questions.forEach { q ->
            assertEquals(3, q.options.map(Answers::normalise).toSet().size)
            assertTrue(q.correctAnswer in q.options)
        }
        val arabicFirst = questions.count { it.arabicToEnglish }
        assertTrue("$arabicFirst of 333", arabicFirst in 120..213)
    }

    @Test fun everyWordOfTheQuranCanBeFoundByPastingIt() = runBlocking<Unit> {
        val dao = quran.dao()
        var checked = 0
        for (page in 1..604) for (word in dao.wordsOnPage(page)) {
            val key = searchKey(word.text)
            if (key.isEmpty()) continue // a single alef or hamza
            assertTrue("${word.text} ${word.surah}:${word.ayah}", dao.formsFor(key, 100).any { it.lemmaId == word.lemmaId })
            checked++
        }
        assertTrue("$checked", checked > 77_000)
    }

    @Test fun wordsAreFoundFromEverydayArabicVersesAndEnglish() = runBlocking<Unit> {
        val finder = WordFinder(quran.dao())
        suspend fun first(text: String) = finder.find(text).first().words.first().lemma.meaning
        assertEquals("prayer", first("الصلاة"))
        assertEquals("night", first("وَاللَّيْلِ"))
        assertEquals("book, scripture", first("كتاب"))
        assertEquals("the Most Gracious", first("الرحمن"))
        val verse = finder.find("مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَى")
        assertEquals(5, verse.size)
        assertEquals("Lord", verse[2].words.single().lemma.meaning)
        assertTrue(finder.find("mountain").single().words.any { it.lemma.meaning == "mountain" })
        assertTrue(finder.find("تلفزيون").single().words.isEmpty())
        assertTrue(finder.find("x").isEmpty())
    }

    @Test fun verseLessonsAskEveryWordInOrder() = runBlocking<Unit> {
        val lesson = VerseLesson.load(quran.dao(), Knowledge(emptyList()), 93, 1, 3)
        assertEquals("Ad-Duhaa 1 to 3".take(4), lesson.title.take(4))
        assertEquals(listOf("By the morning brightness", "And the night", "when", "it covers with darkness", "Not", "has forsaken you"),
            lesson.steps.take(6).map { it.answer })
        assertEquals(lesson, VerseLesson.load(quran.dao(), Knowledge(emptyList()), 93, 1, 3)) // the notification depends on this
        for (surah in listOf(1, 2, 36, 67, 112)) {
            val last = quran.dao().surah(surah).ayahCount
            VerseLesson.load(quran.dao(), Knowledge(emptyList()), surah, 1, minOf(last, 60)).steps.forEach { s ->
                assertEquals("${s.word.surah}:${s.word.ayah} ${s.answer}", 3, s.options.toSet().size)
                assertTrue(s.answer in s.options)
            }
        }
    }

    @Test fun newWordsComeFromTheCoreListUnlessTheChapterIsChosen() = runBlocking<Unit> {
        val preferences = AppPreferences(context)
        preferences.setNewWordsFrom(NewWords.CORE)
        assertEquals(listOf("from, of", "Allah", "what, that which; not", "in", "no, not"), study().buildSession().map { it.meaning })
        preferences.setNewWordsFrom(NewWords.CHAPTER)
        assertEquals("In (the) name", study().buildSession().first().meaning)
    }

    @Test fun wordsCanBeMarkedKnownAndRemoved() = runBlocking<Unit> {
        val study = study()
        val word = quran.dao().firstWord(2)
        study.mark(word, Mark.KNOWN)
        assertEquals(1, words.progressDao().cards().first().count { it.stage >= 3 })
        assertEquals(5, study.newCount()) // doesn't use up today's new words
        study.remove("lemma:2")
        assertNull(study.card("lemma:2"))
    }

    @Test fun aChapterIsLearnedFiveWordsADayInReadingOrder() = runBlocking<Unit> {
        val study = study()
        val first = study.buildSession()
        assertEquals(5, first.size)
        assertEquals("In (the) name", first.first().meaning)
        first.forEachIndexed { i, c -> study.record(study.meet(c), if (i == 0) Outcome.MISSED else Outcome.FIRST_TRY) }
        // No more new words today, but the missed one is still due.
        assertEquals(listOf(first[0].key), study.buildSession().map { it.key })
        study.record(first[0], Outcome.RECOVERED)
        assertTrue(study.buildSession().isEmpty())
        today++
        val second = study.buildSession()
        assertEquals(first[0].key, second.first().key)
        assertEquals(10, second.size) // five to recall and five new
        assertTrue(second.drop(5).none { c -> first.any { it.key == c.key } })
    }

    @Test fun finishingAChapterShowsItAsUnderstood() = runBlocking<Unit> {
        val study = study()
        assertEquals(0, study.chapterProgress().understoodPercent)
        repeat(60) {
            study.buildSession().forEach { study.record(study.meet(it), Outcome.FIRST_TRY) }
            today++
        }
        val done = study.chapterProgress()
        assertEquals(done.words, done.known)
        assertEquals(100, done.understoodPercent)
        assertTrue(study.quranCoverage() > 10)
    }

    @Test fun tappedAndAddedWordsComeBeforeTheChapter() = runBlocking<Unit> {
        val study = study()
        val word = quran.dao().wordsOnPage(604).first()
        assertTrue(study.addWord(word))
        assertFalse(study.addWord(word))
        study.addBase(50)
        val keys = study.buildSession().map { it.key }
        assertEquals(5, keys.size)
        assertEquals(setOf(word.cardKey, "lemma:50"), keys.take(2).toSet())
    }

    @Test fun readingGoalsCountTimeAndPages() = runBlocking<Unit> {
        val prefs = AppPreferences(context)
        val reading = ReadingRepository(words, prefs) { today }
        prefs.setMinutesGoal(10)
        reading.record(599, listOf(1))
        assertFalse(reading.goalStatus().met)
        reading.record(1, listOf(1))
        assertTrue(reading.goalStatus().met)
        assertTrue(reading.days.first().single().goalMet)
        assertEquals(1, reading.days.first().single().pages)

        today++
        prefs.startKhatmah(today, 30)
        reading.record(60, (1..21).toList())
        assertTrue(reading.goalStatus().met)
        today++
        reading.record(60, (1..21).toList()) // re-reading is not progress through the Quran
        assertEquals(0, reading.goalStatus().done)
        assertEquals(21, reading.khatmahPages())
    }

    @Test fun remindersTeachTodaysWordsAndKeepUpWithTheHour() = runBlocking<Unit> {
        AppPreferences(context).setNewWordsFrom(NewWords.CORE)
        val study = study()
        val manager = QuizManager(quran, study)
        val today = study.buildSession().map { it.key }
        val first = manager.questions(QuizSource.PRACTICE, 1).single()
        assertTrue(first.introduces && first.card.key in today)
        study.meet(first.card)
        study.recordAnswer(first.card.key, correct = true)
        assertEquals(20_001L, words.progressDao().card(first.card.key)!!.dueDay)
        // An hour's worth are all different, and only today's list is new.
        quran.dao().coreLemmas().drop(100).take(12).forEach { study.markBase(it.id, Mark.UNSURE) }
        val hour = manager.questions(QuizSource.PRACTICE, 6)
        assertEquals(6, hour.map { it.card.key }.toSet().size)
        val more = manager.questions(QuizSource.PRACTICE, 6, hour.map { it.card.key }.toSet())
        assertTrue(more.size == 6 && more.none { m -> hour.any { it.card.key == m.card.key } })
        assertTrue((hour + more).filter { it.introduces }.all { it.card.key in today })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderChainTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val notifications get() = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)

    private fun waiting() = notifications.allNotifications.filter { it.channelId == QuizNotificationManager.CHANNEL }
    private fun verse() = notifications.allNotifications.singleOrNull { it.channelId == QuizNotificationManager.VERSE_CHANNEL }
    private fun switch() = notifications.allNotifications.single { it.channelId == QuizNotificationManager.SWITCH_CHANNEL }

    /** Draws a notification's contents, as the notification panel would. */
    private fun RemoteViews.draw(name: String? = null): View {
        val view = apply(context, FrameLayout(context))
        val density = context.resources.displayMetrics.density
        view.measure(View.MeasureSpec.makeMeasureSpec((340 * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        if (name != null) {
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val night = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
            view.draw(Canvas(picture).apply { drawColor(if (night) 0xFF1E2321.toInt() else 0xFFFFFFFF.toInt()) })
            File("build/screenshots").mkdirs()
            File("build/screenshots/$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return view
    }

    private fun View.tap(id: Int) {
        findViewById<View>(id).performClick()
        shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    private fun until(what: String, check: suspend () -> Boolean) = runBlocking {
        val deadline = System.currentTimeMillis() + 15_000
        while (!check()) {
            if (System.currentTimeMillis() > deadline) fail("Timed out: $what")
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
    }

    private fun queued() = WorkManager.getInstance(context).getWorkInfosForUniqueWork("quiz_reminder").get()
        .filter { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }

    @Before fun setUp() = runBlocking<Unit> {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context, Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        )
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        withContext(Dispatchers.IO) { WordDatabase.getDatabase(context).clearAllTables() }
        AppPreferences(context).setChapter(93, 1, 11, 7)
        QuizPreferences(context).apply {
            updatePaused(false)
            updateVersesEnabled(false)
            updateVersesAtOnce(2)
            updateNextVerse(1)
            updateQuizSource(QuizSource.PRACTICE)
            updateNotificationEnabled(true)
            updateNotificationFrequency(5)
            updateTimeRange(0, 0) // all day
        }
    }

    /** Some words met before, so there is something to ask about. */
    private suspend fun meetWords(count: Int = 30) = StudyRepository.create(context).run {
        QuranDatabase.get(context).dao().coreLemmas().drop(20).take(count).forEach { markBase(it.id, Mark.UNSURE) }
    }

    private fun reading() = notifications.allNotifications.filter { it.channelId == QuizNotificationManager.READING_CHANNEL }

    @Test fun surahRemindersComeOnTimeAndFollowThePauseSwitch() = runBlocking<Unit> {
        val preferences = QuizPreferences(context)
        val dao = WordDatabase.getDatabase(context).progressDao()
        val now = java.time.LocalTime.now().minusMinutes(5)
        dao.save(Passage(0, 67, 1, 30, true, Passage.EVERY_DAY, now.hour * 60 + now.minute))
        dao.save(Passage(0, 2, 285, 286, false, Passage.EVERY_DAY, now.hour * 60 + now.minute))
        preferences.updateLastReadingCheck(System.currentTimeMillis() - 20 * 60_000L)
        ReadingReminders.check(context)
        val shown = reading().single()
        assertEquals("Time to read Al-Mulk", shown.extras.getString("android.title"))
        assertEquals(562, shadowOf(shown.contentIntent).savedIntent.getIntExtra(MainActivity.EXTRA_PAGE, 0))
        ReadingReminders.check(context) // once is enough
        assertEquals(1, reading().size)
        val alarms = shadowOf(context.getSystemService(android.app.AlarmManager::class.java))
        assertEquals(1, alarms.scheduledAlarms.size)
        assertTrue(alarms.scheduledAlarms.single().triggerAtTime > System.currentTimeMillis() + 23 * 60 * 60_000L)

        ReminderSwitch.pause(context)
        assertTrue(reading().isEmpty() && alarms.scheduledAlarms.isEmpty())
        ReadingReminders.check(context)
        assertTrue(reading().isEmpty())
        ReminderSwitch.resume(context)
        assertEquals(1, reading().size)
        assertEquals(1, alarms.scheduledAlarms.size)
        // Adding a passage whose time has passed today doesn't pop up at once.
        QuizNotificationManager(context).clearReading()
        dao.save(Passage(0, 36, 1, 83, true, Passage.EVERY_DAY, now.hour * 60 + now.minute))
        ReadingReminders.changed(context)
        ReadingReminders.check(context)
        assertTrue(reading().isEmpty())
    }

    @Test fun aNewWordIsShownNotAskedAndIDontKnowCountsAsMissed() = runBlocking<Unit> {
        val manager = QuizNotificationManager(context)
        val dao = WordDatabase.getDatabase(context).progressDao()
        val question = QuizManager.create(context).questions(QuizSource.PRACTICE, 1).single()
        manager.showQuizzes(listOf(question))
        val view = waiting().single().bigContentView.draw()
        assertEquals(View.GONE, view.findViewById<View>(R.id.english_options).visibility)
        assertEquals(question.card.meaning, view.findViewById<TextView>(R.id.meet_meaning).text.toString())
        view.tap(R.id.meet_ok)
        assertTrue(waiting().isEmpty())
        until("met") { dao.card(question.card.key)?.met == true }

        val asked = (1..40).firstNotNullOf {
            QuizManager.create(context).questions(QuizSource.PRACTICE, 9, introduce = false).firstOrNull { it.arabicToEnglish }
        }
        manager.showQuizzes(listOf(asked))
        waiting().single().bigContentView.draw().tap(R.id.option_unsure)
        assertTrue(waiting().isEmpty())
        until("missed") { dao.card(asked.card.key)?.lapses == 1 }
        until("the meaning") { ShadowToast.getTextOfLatestToast() == "${asked.card.arabic} = ${asked.card.meaning}" }
    }

    @Test fun eachReminderQueuesTheNext() = runBlocking<Unit> {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        QuizScheduler.ensureScheduled(context)
        QuizScheduler.ensureScheduled(context) // opening the app again must not add a second chain
        assertEquals(1, queued().size)
        val driver = WorkManagerTestInitHelper.getTestDriver(context)!!
        var id = queued().single().id
        repeat(3) {
            driver.setInitialDelayMet(id)
            val deadline = System.currentTimeMillis() + 15_000
            while ((queued().isEmpty() || queued().any { it.id == id }) && System.currentTimeMillis() < deadline) Thread.sleep(50)
            val next = queued().single()
            assertTrue(next.id != id)
            id = next.id
        }
        assertEquals(3, waiting().size) // each one stays until it is answered
        QuizPreferences(context).updateNotificationEnabled(false)
        QuizScheduler.reschedule(context)
        assertTrue(queued().isEmpty())
    }

    @Test fun nothingIsShownWithoutPermission() = runBlocking<Unit> {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val result = TestListenableWorkerBuilder<QuizWorker>(context).build().doWork()
        assertEquals(ListenableWorker.Result.success(), result)
        assertEquals(0, notifications.size())
    }

    @Test fun answeringClearsTheQuestionAtOnce() = runBlocking<Unit> {
        val manager = QuizNotificationManager(context)
        meetWords()
        val question = QuizManager.create(context).questions(QuizSource.PRACTICE, 20, introduce = false).first { it.arabicToEnglish }
        manager.showQuizzes(listOf(question))
        val view = waiting().single().bigContentView.draw()
        val right = question.options.indexOf(question.correctAnswer)
        val buttons = listOf(R.id.option_1, R.id.option_2, R.id.option_3)
        assertEquals(question.options, buttons.map { view.findViewById<TextView>(it).text.toString() })
        view.tap(buttons[(right + 1) % 3])
        assertTrue(waiting().isEmpty())
        val dao = WordDatabase.getDatabase(context).progressDao()
        until("the miss is saved") { dao.card(question.card.key)?.lapses == 1 }
        assertEquals(LocalDate.now().toEpochDay(), dao.card(question.card.key)!!.dueDay)
        until("the message") { ShadowToast.getTextOfLatestToast()?.startsWith("Not quite: ") == true }
    }

    @Test fun anHourAwayBringsSixQuestionsAndNoMoreThanTwelve() = runBlocking<Unit> {
        meetWords()
        QuizPreferences(context).updateNotificationFrequency(10)
        QuizPreferences(context).updateLastReminder(System.currentTimeMillis() - 60 * 60_000L)
        TestListenableWorkerBuilder<QuizWorker>(context).build().doWork()
        assertEquals(6, waiting().size)
        repeat(8) { TestListenableWorkerBuilder<QuizWorker>(context).build().doWork() }
        assertEquals(12, waiting().size)
    }

    @Test fun pausingHidesEverythingAndResumingBringsItBack() = runBlocking<Unit> {
        meetWords()
        QuizPreferences(context).updateVersesEnabled(true)
        QuizNotificationManager(context).showQuizzes(QuizManager.create(context).questions(QuizSource.PRACTICE, 4))
        VerseWorker.showNext(context)
        ReminderSwitch.refresh(context)
        assertEquals(4, waiting().size)
        assertNotNull(verse())
        assertTrue(switch().flags and Notification.FLAG_ONGOING_EVENT != 0)

        switch().bigContentView.draw("notification-switch").tap(R.id.switch_button)
        until("paused") { waiting().isEmpty() && verse() == null && switch().extras.getString("android.title") == "Reminders are paused" }
        assertTrue(queued().isEmpty())
        // Even a reminder that was already on its way stays quiet.
        TestListenableWorkerBuilder<QuizWorker>(context).build().doWork()
        assertTrue(waiting().isEmpty())

        switch().deleteIntent.send() // swiped away by mistake
        switch().bigContentView.draw("notification-switch-paused").tap(R.id.switch_button)
        until("resumed") { waiting().size == 4 && switch().extras.getString("android.title") == "Reminders are on" }
        assertEquals(1, queued().size)
    }

    @Test fun aVerseIsAnsweredWordByWordInTheNotification() = runBlocking<Unit> {
        val study = StudyRepository.create(context)
        // The last word hasn't been met, so it is shown and not scored.
        QuranDatabase.get(context).dao().wordsInRange(93, 1, 2).dropLast(1).forEach { study.meet(it) }
        VerseWorker.showNext(context)
        val lesson = VerseLesson.load(QuranDatabase.get(context).dao(), study.knowledge(), 93, 1, 2)
        assertEquals(4, lesson.steps.size)
        lesson.steps.forEachIndexed { i, step ->
            until("word $i") { verse()?.extras?.getString("android.title") == step.word.text }
            val view = verse()!!.bigContentView.draw()
            if (!step.met) {
                assertEquals(step.answer, view.findViewById<TextView>(R.id.meet_meaning).text.toString())
                view.tap(R.id.meet_ok)
                return@forEachIndexed
            }
            val buttons = listOf(R.id.option_1, R.id.option_2, R.id.option_3)
            assertEquals(step.options, buttons.map { view.findViewById<TextView>(it).text.toString() })
            view.tap(buttons[step.options.indexOf(step.answer)])
        }
        until("finished") { verse() == null }
        until("score") { ShadowToast.getTextOfLatestToast()?.endsWith("3 of 3 correct") == true }
        until("moves on") { QuizPreferences(context).quizSettings.first().nextVerse == 3 }
    }

    private fun drawAll(theme: String) = runBlocking {
        val manager = QuizNotificationManager(context)
        meetWords()
        val all = QuizManager.create(context).questions(QuizSource.CORE, 60)
        val questions = all.filter { !it.introduces }
        for ((name, q) in listOf("arabic" to questions.first { it.arabicToEnglish }, "english" to questions.first { !it.arabicToEnglish }, "new" to all.first { it.introduces })) {
            manager.showQuizzes(listOf(q))
            waiting().last().bigContentView.draw("notification-$name-$theme")
            waiting().last().contentView.draw("notification-$name-small-$theme")
            manager.clearAllQuestions()
        }
        val dao = QuranDatabase.get(context).dao()
        manager.showVerse(VerseLesson.load(dao, Knowledge(emptyList()), 93, 1, 3), 5, 3, 3)
        verse()!!.bigContentView.draw("notification-verse-new-$theme")
        val study = StudyRepository.create(context)
        dao.wordsInRange(93, 1, 3).forEach { study.meet(it) }
        manager.showVerse(VerseLesson.load(dao, study.knowledge(), 93, 1, 3), 5, 3, 3)
        verse()!!.bigContentView.draw("notification-verse-$theme")
    }

    @Config(qualifiers = "w400dp-h860dp-xhdpi") @Test fun drawnInLightMode() { drawAll("light") }
    @Config(qualifiers = "w400dp-h860dp-night-xhdpi") @Test fun drawnInDarkMode() { drawAll("dark") }
}
