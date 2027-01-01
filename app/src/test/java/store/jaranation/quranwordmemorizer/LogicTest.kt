package store.jaranation.quranwordmemorizer

import store.jaranation.quranwordmemorizer.data.quran.searchKey
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.quiz.Answers
import store.jaranation.quranwordmemorizer.quiz.Answers.normalise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import store.jaranation.quranwordmemorizer.data.local.ReadingDay
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.learn.RecallSession
import store.jaranation.quranwordmemorizer.learn.RecallSession.Outcome
import store.jaranation.quranwordmemorizer.learn.Srs
import store.jaranation.quranwordmemorizer.quiz.ActiveHours
import store.jaranation.quranwordmemorizer.reading.ReadingPlan
import store.jaranation.quranwordmemorizer.reading.ReadingTracker
import java.time.LocalDateTime

private fun card(key: String) = ReviewCard(key, null, key, key, "", "", "")

class SrsTest {
    @Test fun rememberedWordsReturnLaterAndLater() {
        var c = Srs.answer(card("a"), knew = false, today = 100, now = 0)
        c = Srs.recovered(c, 100, 0)
        val gaps = mutableListOf<Long>()
        repeat(9) {
            val day = c.dueDay
            c = Srs.answer(c, true, day, 0)
            gaps += c.dueDay - day
        }
        assertEquals(listOf<Long>(1, 3, 7, 14, 30, 60, 120, 240, 240), gaps)
    }

    @Test fun newWordAlreadyKnownSkipsTomorrow() {
        val c = Srs.answer(card("a"), true, 100, 0)
        assertEquals(103, c.dueDay)
        assertEquals(100, c.introducedDay)
    }

    @Test fun missedWordStaysDueTodayUntilRecalled() {
        val c = Srs.answer(card("a").copy(reps = 5, stage = 6, dueDay = 100), false, 100, 0)
        assertEquals(100, c.dueDay)
        assertEquals(3, c.stage)
        assertEquals(1, c.lapses)
        assertEquals(101, Srs.recovered(c, 100, 0).dueDay)
    }

    @Test fun practisingEarlyDoesNotInflateProgress() {
        val c = card("a").copy(reps = 3, stage = 3, dueDay = 107)
        val after = Srs.answer(c, true, 101, 0)
        assertEquals(3, after.stage)
        assertEquals(107, after.dueDay)
    }

    @Test fun newWordsPauseWhenReviewsPileUp() {
        assertEquals(5, Srs.newWordAllowance(5, 0, 0))
        assertEquals(2, Srs.newWordAllowance(5, 3, 10))
        assertEquals(2, Srs.newWordAllowance(5, 0, 25))
        assertEquals(0, Srs.newWordAllowance(5, 0, 40))
        assertEquals(0, Srs.newWordAllowance(5, 9, 0))
    }
}

class RecallSessionTest {
    @Test fun missedWordReturnsAfterThreeOthersUntilRecalled() {
        val s = RecallSession(listOf("a", "b", "c", "d", "e").map(::card))
        assertEquals(Outcome.MISSED, s.answer(false))
        val seen = mutableListOf<String>()
        repeat(3) { seen += s.current!!.key; s.answer(true) }
        assertEquals(listOf("b", "c", "d"), seen)
        assertEquals("a", s.current!!.key)
        assertEquals(Outcome.MISSED_AGAIN, s.answer(false))
        assertEquals("e", s.current!!.key)
        s.answer(true)
        assertEquals(Outcome.RECOVERED, s.answer(true))
        assertNull(s.current)
        assertEquals(4, s.firstTryCorrect)
        assertEquals(1, s.missedCount)
        assertEquals(5, s.finished)
    }

    @Test fun lastWordMissedComesStraightBack() {
        val s = RecallSession(listOf(card("a")))
        s.answer(false)
        assertEquals("a", s.current!!.key)
    }
}

class ReadingTest {
    @Test fun pageCountsOnceAfterTwentySeconds() {
        val t = ReadingTracker()
        t.show(5)
        assertEquals(listOf(5), (1..60).mapNotNull { t.tick().finishedPage })
        t.show(6)
        repeat(19) { assertNull(t.tick().finishedPage) }
        t.show(7) // flicked past page 6
        assertEquals(listOf(7), (1..20).mapNotNull { t.tick().finishedPage })
    }

    @Test fun timeStopsWhenThePhoneIsLeftOpen() {
        val t = ReadingTracker()
        t.show(1)
        assertEquals(300, (1..1000).count { t.tick().counts })
        t.touch()
        assertTrue(t.tick().counts)
    }

    @Test fun khatmahSharesRemainingPages() {
        assertEquals(21, ReadingPlan.pagesForToday(604, 0, 0, 29))
        assertEquals(604 - 300, ReadingPlan.pagesForToday(604, 300, 29, 29))
        assertEquals(304, ReadingPlan.pagesForToday(604, 300, 40, 29)) // overdue
        assertEquals(0, ReadingPlan.pagesForToday(604, 604, 10, 29))
        // Following the plan each day finishes exactly on time.
        var read = 0
        for (day in 0L..29L) read += ReadingPlan.pagesForToday(604, read, day, 29)
        assertEquals(604, read)
    }

    private fun met(vararg days: Long) = days.map { ReadingDay(it, goalMet = true) }

    @Test fun streakIgnoresUnfinishedToday() {
        assertEquals(3, ReadingPlan.streak(met(7, 8, 9), 10))
        assertEquals(4, ReadingPlan.streak(met(7, 8, 9, 10), 10))
        assertEquals(0, ReadingPlan.streak(met(7, 8), 10))
    }

    @Test fun goalStepsUpOnlyAfterAGoodWeek() {
        assertNull(ReadingPlan.nextStep(10, 5, met(5, 6, 7, 8, 9, 10), 10)) // only 6 days at this level
        assertEquals(15, ReadingPlan.nextStep(10, 4, met(5, 6, 7, 8, 9), 10))
        assertNull(ReadingPlan.nextStep(10, 0, met(5, 6, 7, 8), 10))
        assertNull(ReadingPlan.nextStep(60, 0, met(4, 5, 6, 7, 8, 9), 10))
    }
}

class RemindersTest {
    private fun at(hour: Int, minute: Int = 0) = LocalDateTime.of(2027, 1, 1, hour, minute)

    @Test fun waitsForTheIntervalInsideActiveHours() {
        assertEquals(60, ActiveHours(8, 22).delayUntilNext(at(10), 60).toMinutes())
    }

    @Test fun skipsTheNight() {
        assertEquals(10 * 60 + 30, ActiveHours(8, 22).delayUntilNext(at(21, 30), 60).toMinutes())
        assertEquals(6 * 60, ActiveHours(8, 22).delayUntilNext(at(2), 60).toMinutes())
        assertFalse(ActiveHours(8, 22).contains(at(22)))
    }

    @Test fun supportsHoursPastMidnight() {
        val night = ActiveHours(20, 2)
        assertTrue(night.contains(at(23)))
        assertTrue(night.contains(at(1)))
        assertFalse(night.contains(at(12)))
        assertEquals(18 * 60, night.delayUntilNext(at(2), 60).toMinutes())
    }

    @Test fun everyReminderLandsInsideActiveHours() {
        for (start in 0..23) for (end in 0..23) for (hour in 0..23) for (gap in listOf(1L, 15L, 60L, 240L)) {
            val hours = ActiveHours(start, end)
            val delay = hours.delayUntilNext(at(hour, 37), gap)
            assertTrue("$start-$end at $hour +$gap", hours.contains(at(hour, 37).plus(delay)) && delay.toMinutes() >= gap)
        }
    }

    @Test fun answersThatMeanTheSameAreTheSame() {
        assertEquals(normalise("(of) Allah"), normalise("Allah"))
        assertEquals(normalise("The Earth"), normalise("the earth,"))
        assertEquals(normalise("كِتَاب"), normalise("كتاب"))
    }

    @Test fun lookalikeMeaningsAreNotOfferedTogether() {
        for ((a, b) in listOf("he came" to "he came, brought", "but" to "but, however", "from, of" to "from, about",
            "for them" to "for them", "Lord" to "your Lord", "he feared" to "he feared, was in awe")) assertTrue("$a / $b", Answers.alike(a, b))
        for ((a, b) in listOf("day" to "night", "he said" to "he came", "in" to "on, upon")) assertFalse("$a / $b", Answers.alike(a, b))
        assertEquals(listOf("night", "earth"), Answers.different("day", listOf("day", "night", "the night", "earth", "sky"), 2) { it })
    }

    @Test fun anHourAwayLeavesSixQuestions() {
        val hours = ActiveHours(8, 22)
        assertEquals(6, hours.dueBetween(at(10), at(11), 10, 12))
        assertEquals(1, hours.dueBetween(at(10), at(10, 10), 10, 12))
        assertEquals(0, hours.dueBetween(at(10), at(10, 4), 10, 12))
        assertEquals(12, hours.dueBetween(at(8), at(20), 5, 12)) // never more than can wait
        assertEquals(3, hours.dueBetween(at(8).minusDays(1).withHour(21), at(8, 20), 10, 12).coerceAtMost(3))
        // A night's sleep outside the active hours doesn't count.
        assertEquals(1, hours.dueBetween(at(21, 55).minusDays(1), at(8, 5), 10, 12))
    }

    @Test fun aGuessedNewWordComesBackTomorrow() {
        val c = Srs.introduced(card("a"), 100, 0)
        assertEquals(101, c.dueDay)
        assertEquals(100, c.introducedDay)
        assertEquals(1, c.reps)
        val known = Srs.known(card("b"), 100, 0)
        assertTrue(known.stage >= Srs.KNOWN_STAGE && known.introducedDay == 0L && known.dueDay == 114L)
    }

    @Test fun versesGoRoundTheGoal() {
        assertEquals(1..2, VerseLesson.nextRange(1, 11, 2, 0))
        assertEquals(3..4, VerseLesson.nextRange(1, 11, 2, 3))
        assertEquals(11..11, VerseLesson.nextRange(1, 11, 2, 11))
        assertEquals(1..2, VerseLesson.nextRange(1, 11, 2, 12))
    }

    @Test fun everydaySpellingMatchesTheMushaf() {
        for ((typed, printed) in listOf("الصلاة" to "ٱلصَّلَوٰةَ", "الليل" to "ٱلَّيۡلِ", "القرآن" to "ٱلۡقُرۡءَانَ", "هداهم" to "هُدَىٰهُمۡ")) {
            assertEquals(searchKey(typed), searchKey(printed))
        }
        assertEquals("", searchKey("hello 123"))
    }
}
