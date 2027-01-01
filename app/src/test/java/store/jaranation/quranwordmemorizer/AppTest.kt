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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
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
                QuizPreferences(app).apply {
                    updatePaused(false)
                    updateNextVerse(1)
                    updateVersesAtOnce(2)
                }
                AppPreferences(app).apply {
                    setMinutesGoal(10)
                    setChapter(93, 1, 11, 7)
                    setNewWordsFrom(NewWords.CORE)
                    setNewWordsPerDay(5)
                    setTheme(ThemeMode.SYSTEM)
                    setReaderMode(ReaderMode.ARABIC)
                    setTranslation(Translation.ROWWAD)
                    setLastPage(1)
                }
            }
        }
    }).around(compose)

    /** Waits while moving the phone's clock on, which otherwise stands still and freezes short pauses in the app. */
    private fun until(check: () -> Boolean) = compose.waitUntil(20_000) {
        shadowOf(android.os.Looper.getMainLooper()).idleFor(50, java.util.concurrent.TimeUnit.MILLISECONDS)
        check()
    }
    private fun waitFor(text: String) =
        until { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screenshots/$name.png")
    }

    @Before fun ready() = waitFor("Read the Quran")

    @Test fun practiceBringsMissedWordsBack() {
        waitFor("5 new")
        shot("today")
        compose.onNodeWithText("Start practice").performScrollTo().performClick()
        waitFor("Say what it means")
        shot("recall-question")
        tap("Check")
        waitFor("from, of")
        shot("recall-answer")
        tap("Missed it")
        repeat(5) { // four others and the missed one, in both directions
            waitFor("then check.")
            if (it == 0) shot("recall-english")
            tap("Check")
            waitFor("Knew it")
            tap("Knew it")
        }
        waitFor("You knew 4 of 5 the first time")
        tap("Done")
        waitFor("All done for today")
        tap("Progress")
        waitFor("Day streak")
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
        tap("Both")
        waitFor("All praise is due to Allah")
        compose.onNodeWithText("All praise is due to Allah", substring = true).performClick()
        waitFor("God\u2019s unique name")
        shot("reader-both")
        tap("Itani")
        waitFor("Praise be to Allah, Lord of the Worlds.")
        tap("English")
        waitFor("Guide us to the straight path.")
        until { // no Arabic verses left
            compose.onAllNodes(hasText("\u0661", substring = true)).fetchSemanticsNodes().isEmpty()
        }
        shot("reader-itani")
        tap("Rowwad")
        waitFor("All praise is due to Allah")
        tap("Arabic")
        compose.onNodeWithContentDescription("Bookmark this page").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Remove bookmark"), 10_000)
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
        tap("Continue page 1")
        waitFor("\u0661") // the marker of verse 1
        compose.onNode(hasText("\u0661", substring = true)).performTouchInput { click(Offset(width - 30f, 70f)) }
        waitFor("In (the) name")
        waitFor("Base word")
        shot("word-sheet")
        tap("Add to my practice")
        waitFor("In your practice")
        androidx.test.espresso.Espresso.pressBack()
        until { compose.onAllNodesWithText("Base word").fetchSemanticsNodes().isEmpty() }

        compose.onRoot().performTouchInput { swipeRight() } // like turning a printed mushaf's page
        waitFor("Page 2")
        val progress = WordDatabase.getDatabase(ApplicationProvider.getApplicationContext()).progressDao()
        repeat(30) {
            compose.mainClock.advanceTimeBy(1000)
            compose.waitForIdle()
            Thread.sleep(20)
        }
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Continue page 2")
        until { runBlocking { progress.readingDays().first().singleOrNull()?.pages ?: 0 } >= 1 }
        val day = runBlocking { progress.readingDays().first().single() }
        assertTrue("${day.seconds}s", day.seconds in 20..120)
        assertEquals(1, runBlocking { progress.cards().first() }.size)
    }

    @Test fun goalsAndChapterCanBeChanged() {
        tap("Goal")
        waitFor("Finish the whole Quran")
        shot("goal")
        compose.onNodeWithText("30 days, 21 a day").performScrollTo().performClick()
        waitFor("0 of 604 pages read")
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("of 21")
        tap("Learn")
        compose.onNodeWithText("Change chapter or pace").performScrollTo().performClick()
        waitFor("Choose another surah")
        tap("Choose another surah")
        waitFor("Find a surah")
        compose.onNodeWithText("Find a surah").performTextInput("mulk")
        waitFor("Al-Mulk")
        tap("Al-Mulk")
        waitFor("To verse")
        shot("chapter")
        tap("Save")
        waitFor("Al-Mulk, verses 1 to 30")
    }

    @Test fun aVerseIsPractisedWordByWord() {
        compose.onNodeWithText("Go word by word").performScrollTo().performClick()
        waitFor("By the morning brightness")
        shot("verse")
        tap("By the morning brightness")
        // The options are locked for a moment while the answer shows.
        compose.waitForIdle()
        until { compose.onAllNodes(hasText("1 of 4")).fetchSemanticsNodes().isNotEmpty() }
        until { compose.onAllNodes(hasText("And the night") and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("And the night") and hasClickAction()).performClick()
        until { compose.onAllNodes(hasText("when") and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        // A wrong answer waits for "Continue".
        compose.onAllNodes(hasClickAction() and isEnabled() and !hasText("when") and hasAnyText())[0].performClick()
        waitFor("Continue")
        shot("verse-wrong")
        tap("Continue")
        until { compose.onAllNodes(hasText("it covers with darkness") and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("it covers with darkness") and hasClickAction()).performClick()
        waitFor("3 of 4 correct")
        shot("verse-summary")
        compose.onNodeWithText("Add these to my practice").performScrollTo().performClick()
        waitFor("Added to your practice")
        compose.onNodeWithText("Next verses").performScrollTo().performClick()
        waitFor("Ad-Duha 3 to 4")
    }

    private fun hasAnyText() = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Text)

    @Test fun wordsAreFoundSavedAndQuizzed() {
        tap("Learn")
        waitFor("The core 333")
        shot("learn")
        compose.onNodeWithText("See the words").performScrollTo().performClick()
        waitFor("Quiz me on all 333")
        waitFor("from, of")
        shot("words")
        compose.onNodeWithText("Arabic or English").performTextInput("الضحى")
        waitFor("daylight")
        shot("words-search")
        compose.onNode(hasContentDescription("Add", substring = true)).performClick()
        waitFor("Up next")
        compose.onNodeWithContentDescription("Clear").performClick()
        waitFor("My words (1)")
        tap("My words (1)")
        waitFor("Up next")
        compose.onNodeWithText("daylight", substring = true).performClick()
        waitFor("Practise this verse")
        shot("words-sheet")
        androidx.test.espresso.Espresso.pressBack()
        until { compose.onAllNodesWithText("Practise this verse").fetchSemanticsNodes().isEmpty() }
        tap("Core 333")
        tap("Quiz me on all 333")
        waitFor("0 of 10")
        shot("quiz")
        repeat(10) { n ->
            waitFor("$n of 10")
            until { compose.onAllNodes(hasClickAction() and isEnabled() and hasAnyText()).fetchSemanticsNodes().size == 3 }
            compose.onAllNodes(hasClickAction() and isEnabled() and hasAnyText())[0].performClick()
            until {
                compose.onAllNodes(hasText("Continue")).fetchSemanticsNodes().isNotEmpty() ||
                    compose.onAllNodes(hasText("$n of 10")).fetchSemanticsNodes().isEmpty()
            }
            if (compose.onAllNodes(hasText("Continue")).fetchSemanticsNodes().isNotEmpty()) {
                if (n == 0) shot("quiz-wrong")
                tap("Continue")
            }
        }
        waitFor("of 10 correct")
        shot("quiz-summary")
    }

    @Test fun textFromAnotherAppIsLookedUp() {
        compose.activityRule.scenario.onActivity {
            it.startActivity(android.content.Intent(it, MainActivity::class.java))
            org.robolectric.util.ReflectionHelpers.callInstanceMethod<Unit>(
                it, "onNewIntent", org.robolectric.util.ReflectionHelpers.ClassParameter.from(
                    android.content.Intent::class.java,
                    android.content.Intent(android.content.Intent.ACTION_PROCESS_TEXT).putExtra(android.content.Intent.EXTRA_PROCESS_TEXT, "وَٱلَّيْلِ إِذَا سَجَىٰ")
                )
            )
        }
        waitFor("Add all 3 to my practice")
        shot("words-pasted")
        tap("Add all 3 to my practice")
        until { compose.onAllNodesWithText("Up next").fetchSemanticsNodes().size == 3 }
    }

    @Test fun settingsAndDarkMode() {
        compose.onNodeWithContentDescription("Settings").performClick()
        waitFor("Word questions")
        shot("settings")
        compose.onNodeWithText("Choose the chapter").performScrollTo()
        shot("settings-2")
        compose.onNodeWithText("ClearQuran").performScrollTo()
        shot("credits")
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        shot("settings-dark")
        compose.onNodeWithContentDescription("All reminders").performClick()
        waitFor("Paused. Nothing will pop up.")
        compose.onNodeWithContentDescription("All reminders").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        waitFor("Read the Quran")
        shot("today-dark")
        compose.onNodeWithText("Change how often").performScrollTo()
        shot("today-dark-2")
        tap("Learn")
        waitFor("The core 333")
        shot("learn-dark")
        compose.onNodeWithText("Change chapter or pace").performScrollTo()
        shot("learn-dark-2")
        compose.onNodeWithText("Verse practice").performScrollTo().performClick()
        waitFor("By the morning brightness")
        shot("verse-dark")
    }
}
