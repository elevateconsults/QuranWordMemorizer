package store.jaranation.quranwordmemorizer

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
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
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import store.jaranation.quranwordmemorizer.data.local.Passage
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.ReaderMode
import store.jaranation.quranwordmemorizer.data.preferences.ThemeMode
import store.jaranation.quranwordmemorizer.data.preferences.Translation
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.StudyRepository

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
                Passage.STARTERS.forEach { WordDatabase.getDatabase(app).progressDao().save(it) }
                QuizPreferences(app).apply {
                    updatePaused(false)
                    updateNextVerse(1)
                    updateVersesAtOnce(2)
                }
                AppPreferences(app).apply {
                    setMinutesGoal(10)
                    setCoreChecked(0, done = false)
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
    private fun openTab(text: String) = compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Selected)).performClick()
    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/screenshots/$name.png")
    }

    private fun shows(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    private fun scrollTap(text: String) = compose.onAllNodesWithText(text)[0].performScrollTo().performClick()

    /** Goes through a session until [end] is shown, doing [step] whenever there is a button to press. */
    private fun through(end: String, step: () -> Unit) {
        repeat(600) { // taps made while an answer is being saved do nothing
            until {
                listOf("Got it", "Check").any(::shows) ||
                    compose.onAllNodes(hasText(end, substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            if (compose.onAllNodes(hasText(end, substring = true)).fetchSemanticsNodes().isNotEmpty()) return
            if (listOf("Got it", "Check").any(::shows)) step()
        }
        org.junit.Assert.fail("Never reached: $end")
    }

    /** Every new page of 1.4, in the order a person would meet them. */
    private fun tour(look: String) {
        shot("t1-today-$look")
        compose.onNodeWithText("Quick check").performScrollTo()
        shot("t2-today-$look")
        compose.onNodeWithText("Change how often").performScrollTo()
        shot("t3-today-$look")
        // Sort the chapter.
        scrollTap("Sort the words")
        waitFor("Tap to see the meaning")
        shot("sort-$look")
        tap("Tap to see the meaning")
        waitFor("By the morning brightness")
        for (mark in listOf("New", "Not sure", "Know")) {
            compose.onAllNodes(hasText(mark) and hasClickAction()).onLast().performClick()
            waitFor("Tap to see the meaning")
        }
        shot("sort-4-$look")
        tap("Keep these colours and finish")
        waitFor("All sorted")
        shot("sort-done-$look")
        // Study the first verses.
        tap("Start studying")
        waitFor("New word")
        waitFor("In its verse")
        shot("lesson-meet-$look")
        val seen = mutableSetOf<String>()
        through("Next verses") {
            if (shows("Got it")) tap("Got it") else {
                val kind = listOf("This word", "These words together", "The whole verse").first(::shows)
                if (seen.add(kind)) shot("lesson-${kind.substringAfterLast(' ')}-$look")
                tap("Check")
                waitFor("Knew it")
                if (seen.add("$kind answer")) shot("lesson-${kind.substringAfterLast(' ')}-answer-$look")
                tap(if (seen.add("missed")) "Missed it" else "Knew it")
            }
        }
        shot("lesson-done-$look")
        tap("Next verses")
        waitFor("Ad-Duha 4")
        back()
        // The chapter with its colours.
        waitFor("Read the Quran")
        scrollTap("See every word")
        waitFor("Tap a word to see its parts")
        shot("passage-$look")
        compose.onNode(hasText("\u0661", substring = true) and hasText("\u0662", substring = true)).performTouchInput { click(Offset(width * 0.9f, 80f)) }
        waitFor("How well do you know it?")
        compose.mainClock.advanceTimeBy(1000)
        shot("passage-word-$look")
        compose.onAllNodes(hasText("Know") and hasClickAction()).onLast().performClick()
        until { !shows("How well do you know it?") }
        back()
        // Quick check.
        waitFor("Read the Quran")
        scrollTap("Start the check")
        waitFor("Say what each word means.")
        shot("check-$look")
        tap("Show the meanings")
        waitFor("Tap any word you missed.")
        tap("from, of")
        waitFor("Next, I missed 1")
        shot("check-answer-$look")
        tap("Next, I missed 1")
        waitFor("8 of 33")
        back()
        waitFor("Carry on")
        // My surahs.
        compose.onNodeWithContentDescription("Study Al-Kahf").performScrollTo()
        shot("my-surahs-$look")
        compose.onNodeWithText("Al-Kahf").performClick()
        waitFor("Choose the verses to work on.")
        shot("ranges-$look")
        tap("Verses 11 to 20")
        waitFor("Sort words")
        back(); back()
        waitFor("Read the Quran")
        compose.onNodeWithContentDescription("Change Al-Kahf").performScrollTo().performClick()
        waitFor("Remind me to read it")
        shot("my-surah-edit-$look")
        compose.onNodeWithText("Thu").performScrollTo().performClick()
        tap("Save")
        waitFor("Thu, Fri at 10:00 AM")
        compose.onNodeWithContentDescription("Read Al-Mulk").performScrollTo().performClick()
        waitFor("Page 562")
        back()
        // Joined letters.
        waitFor("Read the Quran")
        openTab("Learn")
        waitFor("The core 333")
        shot("learn-$look")
        scrollTap("Joined letters")
        waitFor("Joined to the front")
        shot("letters-$look")
        waitFor("Start"); tap("Start")
        waitFor("From the Quran")
        shot("letters-card-$look")
        through("Well done") {
            if (shows("Got it")) tap("Got it") else {
                tap("Check")
                waitFor("Knew it")
                if (seen.add("letters")) shot("letters-answer-$look")
                tap("Knew it")
            }
        }
        tap("See the list")
        waitFor("Learning")
        back()
    }

    private fun back() {
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
    }

    @Test fun tourInLight() = tour("light")
    @Config(qualifiers = "w400dp-h860dp-night-xhdpi") @Test fun tourInDark() = tour("dark")
    /** A small phone with large letters turned on. */
    @Config(qualifiers = "w340dp-h640dp-xhdpi", fontScale = 1.3f) @Test fun tourOnASmallPhone() = tour("small")

    @Test fun mySurahsCanBeAddedAndRemoved() {
        compose.onNodeWithContentDescription("Add a surah").performScrollTo().performClick()
        waitFor("Find a surah")
        compose.onNodeWithText("Find a surah").performTextInput("36")
        waitFor("Ya-Sin")
        tap("Ya-Sin")
        waitFor("From verse")
        tap("Save")
        waitFor("Ya-Sin")
        compose.onNodeWithContentDescription("Change Ya-Sin").performScrollTo().performClick()
        waitFor("Remove from My surahs")
        scrollTap("Remove from My surahs")
        waitFor("Read the Quran")
        until { !shows("Ya-Sin") }
    }

    @Test fun aSurahReminderOpensItsPage() {
        compose.activityRule.scenario.onActivity {
            org.robolectric.util.ReflectionHelpers.callInstanceMethod<Unit>(
                it, "onNewIntent", org.robolectric.util.ReflectionHelpers.ClassParameter.from(
                    android.content.Intent::class.java, android.content.Intent().putExtra(MainActivity.EXTRA_PAGE, 562)
                )
            )
        }
        waitFor("Page 562")
    }

    @Before fun ready() = waitFor("Read the Quran")

    @Test fun practiceBringsMissedWordsBack() {
        waitFor("5 new")
        shot("today")
        scrollTap("Practise words")
        waitFor("New word")
        waitFor("from, of")
        shot("meet-word")
        var missed = false
        var asked = 0
        through("the first time") {
            if (shows("Got it")) tap("Got it") else {
                if (asked++ == 0) shot("recall-question")
                tap("Check")
                waitFor("Knew it")
                if (!missed) shot("recall-answer")
                tap(if (missed) "Knew it" else "Missed it")
                missed = true
            }
        }
        shot("recall-done")
        waitFor("You knew 4 of 5 the first time")
        tap("Done")
        waitFor("All done for today")
        scrollTap("Practise my 5 words")
        waitFor("0 of 5")
        through("Practice complete") {
            tap("Check")
            waitFor("Knew it")
            tap("Knew it")
        }
        waitFor("Keep practising")
        shot("recall-summary")
        tap("Done")
        waitFor("Read the Quran")
        openTab("Progress")
        waitFor("Day streak")
        shot("progress")
    }

    @Test fun quranCanBeReadThreeWays() {
        openTab("Read")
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
        compose.onAllNodes(hasText("Not sure") and hasClickAction()).onLast().performClick()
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
        openTab("Learn")
        compose.onNodeWithContentDescription("Change chapter").performScrollTo().performClick()
        waitFor("Choose another surah")
        tap("Choose another surah")
        waitFor("Find a surah")
        compose.onNodeWithText("Find a surah").performTextInput("mulk")
        waitFor("Al-Mulk")
        tap("Al-Mulk")
        waitFor("To verse")
        shot("chapter")
        tap("Save")
        waitFor("Verses 1 to 30, 0% known")
    }

    @Test fun aVerseIsPractisedWordByWord() {
        val study = StudyRepository.create(ApplicationProvider.getApplicationContext())
        // All but the last word of the two verses have been met.
        runBlocking {
            QuranDatabase.get(ApplicationProvider.getApplicationContext()).dao().wordsInRange(93, 1, 2).dropLast(1).forEach { study.meet(it) }
        }
        openTab("Learn")
        scrollTap("Verse practice")
        waitFor("Show choices")
        shot("verse")
        tap("Check")
        waitFor("By the morning brightness")
        shot("verse-check")
        tap("Knew it")
        waitFor("1 of 4")
        tap("Show choices")
        waitFor("I don\u2019t know")
        shot("verse-choices")
        compose.onNode(hasText("And the night") and hasClickAction()).performClick()
        waitFor("2 of 4")
        until { shows("Show choices") }
        tap("Show choices")
        waitFor("I don\u2019t know")
        tap("I don\u2019t know")
        waitFor("Continue")
        shot("verse-wrong")
        tap("Continue")
        waitFor("New: it covers with darkness")
        shot("verse-new")
        tap("Got it")
        waitFor("2 of 3 correct")
        shot("verse-summary")
        compose.onNodeWithText("Add these to my practice").performScrollTo().performClick()
        waitFor("Added to your practice")
        compose.onNodeWithText("Next verses").performScrollTo().performClick()
        waitFor("Ad-Duha 3 to 4")
    }

    private fun hasAnyText() = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Text)

    @Test fun wordsAreFoundSavedAndQuizzed() {
        openTab("Learn")
        waitFor("The core 333")
        shot("learn")
        compose.onNodeWithText("See the words").performScrollTo().performClick()
        waitFor("Quiz me on the words")
        waitFor("from, of")
        shot("words")
        compose.onNodeWithText("Arabic or English").performTextInput("الضحى")
        waitFor("morning brightness")
        shot("words-search")
        compose.onNode(hasContentDescription("Add", substring = true)).performClick()
        waitFor("New")
        compose.onNodeWithContentDescription("Clear").performClick()
        waitFor("My words (1)")
        tap("My words (1)")
        waitFor("New")
        compose.onNodeWithText("morning brightness", substring = true).performClick()
        waitFor("Practise this verse")
        shot("words-sheet")
        androidx.test.espresso.Espresso.pressBack()
        until { compose.onAllNodesWithText("Practise this verse").fetchSemanticsNodes().isEmpty() }
        tap("Core 333")
        tap("Quiz me on the words I\u2019ve met")
        waitFor("Meet some words first")
        tap("Done")
        val study = StudyRepository.create(ApplicationProvider.getApplicationContext())
        runBlocking { (1..30).forEach { study.markBase(it, Mark.UNSURE) } }
        tap("Quiz me on the words I\u2019ve met")
        waitFor("0 of 10")
        shot("quiz")
        repeat(10) { n ->
            waitFor("$n of 10")
            until { compose.onAllNodes(hasClickAction() and isEnabled() and hasAnyText()).fetchSemanticsNodes().size == 4 } // with "I don\u2019t know"
            compose.onAllNodes(hasClickAction() and isEnabled() and hasAnyText())[if (n == 0) 3 else 0].performClick()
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
        until { compose.onAllNodesWithText("New").fetchSemanticsNodes().size == 3 }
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
        openTab("Learn")
        waitFor("The core 333")
        shot("learn-dark")
        compose.onNodeWithContentDescription("Change chapter").performScrollTo()
        shot("learn-dark-2")
        compose.onNodeWithText("Verse practice").performScrollTo().performClick()
        waitFor("By the morning brightness")
        shot("verse-dark")
    }
}
