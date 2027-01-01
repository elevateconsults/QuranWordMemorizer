package store.jaranation.quranwordmemorizer

import android.app.Application
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.ReaderMode
import store.jaranation.quranwordmemorizer.data.preferences.ThemeMode
import store.jaranation.quranwordmemorizer.data.preferences.Translation

/** Walks through the real app the way a person would. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class AppTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    // WorkManager must be ready before the activity starts.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            WorkManagerTestInitHelper.initializeTestWorkManager(
                app, Configuration.Builder().setExecutor(SynchronousExecutor()).build()
            )
            // Settings outlive a single test, so put them back to a fresh install's.
            runBlocking {
                withContext(Dispatchers.IO) { WordDatabase.getDatabase(app).clearAllTables() }
                AppPreferences(app).apply {
                    setMinutesGoal(10)
                    setChapter(1, 1, 7, 7)
                    setNewWordsPerDay(5)
                    setTheme(ThemeMode.SYSTEM)
                    setReaderMode(ReaderMode.ARABIC)
                    setTranslation(Translation.ROWWAD)
                    setLastPage(1)
                }
            }
        }
    }).around(compose)

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 20_000)
    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screenshots/$name.png")
    }

    @Before fun ready() = waitFor("Read the Quran")

    @Test fun practiceBringsMissedWordsBack() {
        shot("today")
        waitFor("5 new")
        compose.onNodeWithText("Start practice").performScrollTo().performClick()
        waitFor("Show meaning")
        shot("recall-question")
        tap("Show meaning")
        waitFor("In (the) name")
        shot("recall-answer")
        tap("Missed it")
        repeat(3) { tap("Show meaning"); tap("Knew it") }
        tap("Show meaning")
        waitFor("In (the) name")
        tap("Knew it")
        tap("Show meaning")
        tap("Knew it")
        waitFor("You knew 4 of 5 the first time")
        tap("Done")
        waitFor("All done for today")
        tap("Progress")
        waitFor("5 still learning")
        shot("progress")
    }

    @Test fun quranCanBeReadThreeWays() {
        tap("Read")
        waitFor("Al-Fatihah")
        shot("read")
        compose.onAllNodesWithText("Al-Fatihah")[0].performClick()
        waitFor("Page 1")
        waitFor("The Opening")
        shot("reader-fatihah")
        tap("With translation")
        waitFor("All praise is due to Allah")
        compose.onNodeWithText("All praise is due to Allah", substring = true).performClick()
        waitFor("God\u2019s unique name")
        shot("reader-both")
        tap("Itani")
        waitFor("Praise be to Allah, Lord of the Worlds.")
        tap("Translation")
        waitFor("Guide us to the straight path.")
        compose.waitUntil(20_000) { // no Arabic verses left
            compose.onAllNodes(hasText("\u0661", substring = true)).fetchSemanticsNodes().isEmpty()
        }
        shot("reader-itani")
        tap("Rowwad")
        waitFor("All praise is due to Allah")
        tap("Arabic")
        compose.onNodeWithContentDescription("Bookmark this page").performClick()
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasContentDescription("Remove bookmark"), 10_000)
        compose.onNodeWithContentDescription("Back").performClick()
        tap("Bookmarks")
        waitFor("Page 1")
        tap("Surahs")
        compose.onNodeWithText("Find a surah or page number").performTextInput("604")
        waitFor("Go to page 604")
        tap("Go to page 604")
        waitFor("Al-Ikhlas")
        shot("reader-604")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("604").performTextReplacement("48")
        waitFor("Go to page 48")
        tap("Go to page 48")
        waitFor("\u0662\u0668\u0662") // verse 2:282 fills the whole page
        shot("reader-48")
    }

    @Test fun tappingAWordExplainsItAndReadingIsCounted() {
        tap("Continue at page 1")
        waitFor("\u0661") // the marker of verse 1
        compose.onNode(hasText("\u0661", substring = true)).performTouchInput { click(Offset(width - 30f, 70f)) }
        waitFor("In (the) name")
        waitFor("Base word")
        tap("Add to my practice")
        waitFor("In your practice")
        androidx.test.espresso.Espresso.pressBack()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Base word").fetchSemanticsNodes().isEmpty() }

        compose.onRoot().performTouchInput { swipeRight() } // like turning a printed mushaf's page
        waitFor("Page 2")
        val progress = WordDatabase.getDatabase(ApplicationProvider.getApplicationContext()).progressDao()
        repeat(30) {
            compose.mainClock.advanceTimeBy(1000)
            compose.waitForIdle()
            Thread.sleep(20)
        }
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Continue at page 2")
        compose.waitUntil(20_000) { runBlocking { progress.readingDays().first().singleOrNull()?.pages ?: 0 } >= 1 }
        val day = runBlocking { progress.readingDays().first().single() }
        assertTrue("${day.seconds}s", day.seconds in 20..120)
        assertEquals(1, runBlocking { progress.cards().first() }.size)
    }

    @Test fun goalsAndChapterCanBeChanged() {
        tap("Goal")
        waitFor("Finish the whole Quran")
        shot("goal")
        compose.onNodeWithText("30 days · 21 pages").performScrollTo().performClick()
        waitFor("0 of 604 pages read")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("of 21")
        compose.onNodeWithText("Change chapter or pace").performScrollTo().performClick()
        waitFor("Choose another surah")
        tap("Choose another surah")
        waitFor("Find a surah")
        compose.onNodeWithText("Find a surah").performTextInput("mulk")
        waitFor("Al-Mulk")
        tap("Al-Mulk")
        waitFor("To verse")
        shot("chapter")
        compose.onNodeWithText("Save chapter").performScrollTo().performClick()
        waitFor("Al-Mulk, verses 1 to 30")
    }

    @Test fun learnAndSettingsOpen() {
        tap("Learn")
        waitFor("Word bank")
        compose.onNodeWithText("Word bank").performScrollTo().performClick()
        waitFor("All Words")
        waitFor("Source: quranic")
        shot("wordbank")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Quick quiz").performScrollTo().performClick()
        waitFor("Correct: 0")
        compose.waitUntil(20_000) { compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().size == 5 } // back + 4 answers
        shot("quiz")
        compose.onNodeWithContentDescription("Back").performClick()
        tap("Today")
        compose.onNodeWithContentDescription("Settings").performClick()
        waitFor("Word reminders")
        compose.onNodeWithText("ClearQuran.com").performScrollTo()
        shot("credits")
        compose.onNodeWithText("Dark").performScrollTo()
        tap("Dark")
        shot("settings-dark")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Read the Quran")
        shot("today-dark")
    }
}
