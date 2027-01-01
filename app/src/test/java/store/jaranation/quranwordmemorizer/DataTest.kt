package store.jaranation.quranwordmemorizer

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import store.jaranation.quranwordmemorizer.data.local.Word
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.repository.WordRepository
import store.jaranation.quranwordmemorizer.learn.RecallSession.Outcome
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.notifications.QuizBroadcastReceiver
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.quiz.QuizManager
import store.jaranation.quranwordmemorizer.quiz.QuizManager.Companion.normalise
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler
import store.jaranation.quranwordmemorizer.quiz.QuizWorker
import store.jaranation.quranwordmemorizer.reading.ReadingRepository
import androidx.compose.material3.Surface
import com.github.takahirom.roborazzi.captureRoboImage
import store.jaranation.quranwordmemorizer.ui.screens.WordSheet
import store.jaranation.quranwordmemorizer.ui.theme.QuranWordMemorizerTheme
import store.jaranation.quranwordmemorizer.ui.viewmodels.WordDetail
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataTest {
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun wordDetailsAreDrawn() = runBlocking<Unit> {
        val word = quran.dao().wordsOnPage(2).first { it.ayah == 2 && it.position == 7 }
        val detail = WordDetail(word, quran.dao().lemma(word.lemmaId), "Al-Baqarah 2:2", learning = false)
        captureRoboImage("build/screenshots/word-sheet.png") {
            QuranWordMemorizerTheme { Surface { WordSheet(detail) {} } }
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
        migrations.runMigrationsAndValidate("upgrade.db", 3, true, WordDatabase.MIGRATION_1_2, WordDatabase.MIGRATION_2_3).use {
            it.query("SELECT english_meaning FROM word_bank").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("my word", c.getString(0))
            }
        }
    }

    @Test fun starterWordsLoadOnceWithoutDuplicates() = runBlocking<Unit> {
        words.ensureStarterWords(context)
        val count = words.wordDao().getQuranicWordsCount()
        words.ensureStarterWords(context)
        assertEquals(count, words.wordDao().getQuranicWordsCount())
        assertTrue("$count", count in 295..301)
    }

    @Test fun aChapterIsLearnedFiveWordsADayInReadingOrder() = runBlocking<Unit> {
        val study = study()
        val first = study.buildSession()
        assertEquals(5, first.size)
        assertEquals("In (the) name", first.first().meaning)
        first.forEachIndexed { i, c -> study.record(c, if (i == 0) Outcome.MISSED else Outcome.FIRST_TRY) }
        // No more new words today, but the missed one is still due.
        assertEquals(listOf(first[0].key), study.buildSession().map { it.key })
        study.record(first[0], Outcome.RECOVERED)
        assertTrue(study.buildSession().isEmpty())
        today++
        val second = study.buildSession()
        assertEquals(first[0].key, second.first().key)
        assertEquals(6, second.size)
        assertTrue(second.drop(1).none { c -> first.any { it.key == c.key } })
    }

    @Test fun finishingAChapterShowsItAsUnderstood() = runBlocking<Unit> {
        val study = study()
        assertEquals(0, study.chapterProgress().understoodPercent)
        repeat(60) {
            study.buildSession().forEach { study.record(it, Outcome.FIRST_TRY) }
            today++
        }
        val done = study.chapterProgress()
        assertEquals(done.baseWords, done.known)
        assertEquals(100, done.understoodPercent)
        assertTrue(study.quranCoverage() > 10)
    }

    @Test fun tappedAndAddedWordsComeBeforeTheChapter() = runBlocking<Unit> {
        val study = study()
        val word = quran.dao().wordsOnPage(604).first()
        assertTrue(study.addWord(word))
        assertFalse(study.addWord(word))
        val bank = WordRepository(words.wordDao(), words.progressDao())
        bank.insert(Word(arabicWord = "صبر", englishMeaning = "patience"))
        val keys = study.buildSession().map { it.key }
        assertEquals(5, keys.size)
        assertTrue("lemma:${word.lemmaId}" in keys.take(2) && "bank:1" in keys.take(2))
        bank.delete(words.wordDao().getWordById(1)!!)
        assertNull(words.progressDao().card("bank:1"))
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

    @Test fun remindersFollowTheChosenSource() = runBlocking<Unit> {
        words.ensureStarterWords(context)
        val manager = QuizManager(words, quran, today = { today })
        assertNull(manager.generateQuestion(QuizSettings(quizSource = QuizSource.USER)))
        WordRepository(words.wordDao(), words.progressDao()).insert(Word(arabicWord = "صبر", englishMeaning = "patience"))
        repeat(30) {
            val q = manager.generateQuestion(QuizSettings(quizSource = QuizSource.USER))!!
            assertEquals("patience", q.card.meaning)
        }
        repeat(200) {
            val q = manager.generateQuestion(QuizSettings(quizSource = QuizSource.BOTH))!!
            assertEquals(3, q.options.map(::normalise).distinct().size)
            assertTrue(q.correctAnswer in q.options)
        }
        // With practice under way, reminders ask about those words.
        val study = study()
        val learning = study.buildSession().onEach { study.record(it, Outcome.FIRST_TRY) }.map { it.key }
        repeat(30) { assertTrue(manager.generateQuestion(QuizSettings())!!.card.key in learning) }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderChainTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val notifications get() = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)

    private fun queued() = WorkManager.getInstance(context).getWorkInfosForUniqueWork("quiz_reminder").get()
        .filter { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }

    @Before fun setUp() = runBlocking<Unit> {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context, Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        )
        QuizPreferences(context).apply {
            updateNotificationEnabled(true)
            updateNotificationFrequency(5)
            updateTimeRange(0, 0) // all day
        }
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
        assertEquals(1, notifications.size()) // replaced, not piled up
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

    @Test fun answeringUpdatesTheWordAndShowsTheMeaning() = runBlocking<Unit> {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val study = StudyRepository.create(context)
        val card = study.buildSession().first()
        study.record(card, Outcome.FIRST_TRY)
        val question = QuizManager.create(context).generateQuestion(QuizSettings())!!
        QuizNotificationManager(context).showQuiz(question)
        val shown = notifications.allNotifications.single()
        assertEquals(3, shown.actions.size)
        assertNotNull(shown.contentIntent)

        val wrong = shown.actions.map { shadowOf(it.actionIntent).savedIntent }
            .also { all -> assertEquals(1, all.count { it.getBooleanExtra(QuizNotificationManager.EXTRA_CORRECT, false) }) }
            .first { !it.getBooleanExtra(QuizNotificationManager.EXTRA_CORRECT, true) }
        context.sendBroadcast(Intent(wrong).setClass(context, QuizBroadcastReceiver::class.java))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val dao = WordDatabase.getDatabase(context).progressDao()
        val deadline = System.currentTimeMillis() + 10_000
        while (dao.card(card.key)!!.lapses == 0 && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertEquals(1, dao.card(card.key)!!.lapses)
        assertEquals(LocalDate.now().toEpochDay(), dao.card(card.key)!!.dueDay)
        assertEquals("Not quite", shadowOf(notifications.allNotifications.single()).contentTitle)
    }
}
