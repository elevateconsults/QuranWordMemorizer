package store.jaranation.quranwordmemorizer

import java.time.LocalDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import store.jaranation.quranwordmemorizer.data.local.Passage
import store.jaranation.quranwordmemorizer.data.local.ReadingDay
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.quran.searchKey
import store.jaranation.quranwordmemorizer.learn.RecallSession
import store.jaranation.quranwordmemorizer.learn.RecallSession.Outcome
import store.jaranation.quranwordmemorizer.learn.Rotation
import store.jaranation.quranwordmemorizer.learn.Srs
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.quiz.ActiveHours
import store.jaranation.quranwordmemorizer.quiz.Answers
import store.jaranation.quranwordmemorizer.quiz.Answers.normalise
import store.jaranation.quranwordmemorizer.reading.ReadingPlan
import store.jaranation.quranwordmemorizer.reading.ReadingTimes
import store.jaranation.quranwordmemorizer.reading.ReadingTracker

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

    @Test fun aNewWordIsShownBeforeItIsAsked() {
        val s = RecallSession(listOf("a", "b", "c", "d").map(::card))
        s.met(card("a").copy(reps = 1))
        assertEquals("b", s.current!!.key)
        s.alreadyKnown()
        s.answer(true)
        assertTrue(s.current!!.key == "a" && s.current!!.met)
        assertEquals(4, s.total)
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

class RotationTest {
    private fun words(count: Int, stage: Int) = (1..count).map { card("$stage-$it").copy(reps = 3, stage = stage, lastReviewedAt = it.toLong()) }

    @Test fun everyFamiliarWordComesRoundHoweverMany() {
        val random = Random(1)
        var cards = words(5, 0) + words(200, 5)
        val asked = mutableMapOf<String, Int>()
        for (turn in 1L..1000L) {
            val key = Rotation.pick(cards, 1, random).single().key
            asked.merge(key, 1, Int::plus)
            cards = cards.map { if (it.key == key) it.copy(lastReviewedAt = 1000 + turn) else it }
        }
        assertEquals(205, asked.size)
        val (learning, familiar) = asked.entries.partition { it.key.startsWith("0-") }
        assertTrue(learning.minOf { it.value } > 5 * familiar.maxOf { it.value })
        assertTrue(familiar.sumOf { it.value } >= 450) // the few new words don't crowd out the rest
    }

    @Test fun picksAreDifferentAndNeverMoreThanThereAre() {
        val random = Random(2)
        assertEquals(20, Rotation.pick(words(30, 0) + words(30, 4), 20, random).map { it.key }.toSet().size)
        assertEquals(7, Rotation.pick(words(4, 0) + words(3, 4), 20, random).size)
        assertTrue(Rotation.pick(emptyList(), 5, random).isEmpty())
    }
}

class ReadingTimesTest {
    private val friday = LocalDateTime.of(2027, 1, 1, 12, 0)
    private val kahf = Passage.STARTERS[0]
    private val mulk = Passage.STARTERS[1]

    @Test fun eachSurahHasItsOwnDaysAndTime() {
        assertEquals(friday.plusDays(7).withHour(10), ReadingTimes.next(kahf, friday))
        assertEquals(friday.withHour(10), ReadingTimes.next(kahf, friday.minusDays(6)))
        assertEquals(friday.withHour(21), ReadingTimes.next(mulk, friday))
        assertEquals(friday.plusDays(1).withHour(21), ReadingTimes.next(mulk, friday.withHour(21)))
        assertNull(ReadingTimes.next(Passage.STARTERS[2], friday)) // off until turned on
        assertNull(ReadingTimes.next(mulk.copy(days = 0), friday))
    }

    @Test fun aReminderIsShownOnceAndNotAfterItsTimeHasPassed() {
        assertEquals(friday.withHour(10), ReadingTimes.due(kahf, friday.minusHours(5), friday))
        assertNull(ReadingTimes.due(kahf, friday.minusHours(2), friday))
        assertNull(ReadingTimes.due(kahf, friday.minusHours(5), friday.withHour(9)))
        assertNull(ReadingTimes.due(kahf, friday.minusDays(3), friday.withHour(23)))
        // Last night's, seen just after midnight.
        assertEquals(friday.minusDays(1).withHour(21), ReadingTimes.due(mulk, friday.minusDays(1), friday.withHour(0)))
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

    @Test fun aWordJustMetIsAskedTheSameDay() {
        val c = Srs.meet(card("a"), 100, 0)
        assertTrue(c.met && c.dueDay == 100L && c.introducedDay == 100L)
        assertEquals(101, Srs.answer(c, true, 100, 0).dueDay)
        assertEquals(c, Srs.meet(c, 105, 9)) // seeing it again changes nothing
        // Hundreds of words marked as known don't all return on the same day.
        val known = (1..300).map { Srs.known(card("lemma:$it"), 100, 0) }
        assertTrue(known.all { it.stage >= Srs.KNOWN_STAGE && it.introducedDay == 0L && it.dueDay in 114L..158L })
        assertTrue(known.groupBy { it.dueDay }.values.maxOf { it.size } < 25)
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
