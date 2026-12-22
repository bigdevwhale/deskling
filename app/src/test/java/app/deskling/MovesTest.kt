package app.deskling

import app.deskling.data.Settings
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Moves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** #47–#53: steps ahead, put off till tomorrow, repeats called off, a step as the hardest thing, answers to ask about. */
class MovesTest {
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()
    private val today = d("2026-12-22") // a Tuesday
    private val week = { x: Long -> LocalDate.ofEpochDay(x).dayOfWeek.value <= 5 }
    private fun task(day: Long = 0, deadline: Long = 0, steps: List<Triple<String, Boolean, Long>> = emptyList(), bys: Map<String, Long> = emptyMap()) =
        Task(id = 1, title = "Документы", created = 0, inbox = false, day = day, deadline = deadline)
            .withItems(steps.map { it.first to it.second }, steps.associate { it.first to it.third }, bys = bys)
    private fun book(vararg t: Task, s: Settings = Settings(), on: Long = today) = Book(t.toList(), emptyList(), s, on)

    @Test fun aTaskWithNothingForTodayLeavesTheList() {
        val t = task(today - 1, steps = listOf(Triple("оформить", true, today - 1), Triple("подписать", false, today + 2)))
        val b = book(t)
        assertTrue(b.rests(t)); assertTrue(b.todayList.isEmpty()); assertEquals(listOf(t), b.soon); assertEquals(today + 2, b.comes(t))
        assertTrue(b.sheet(today).tasks.isEmpty())
        // back on its step's day
        assertEquals(listOf(t), book(t, on = today + 2).todayList)
        // an undated step, a due date, an hour today keep it
        assertFalse(book(task(today, steps = listOf(Triple("а", false, today + 2), Triple("б", false, 0)))).todayList.isEmpty())
        assertFalse(book(task(today - 1, today, listOf(Triple("а", false, today + 2)))).todayList.isEmpty())
        assertFalse(book(task(today, steps = listOf(Triple("а", false, today + 2))).copy(time = 900)).todayList.isEmpty())
        // all steps done: still to be stamped
        assertFalse(book(task(today - 1, steps = listOf(Triple("а", true, today - 1)))).todayList.isEmpty())
    }

    @Test fun tomorrowMovesTheStepNotTheTask() {
        val t = task(today + 5, today + 9, listOf(Triple("звонок", false, today), Triple("письмо", false, today + 3)))
        val r = Moves.push(t, today, today + 1)
        assertEquals(today + 5, r.day); assertEquals(today + 1, r.steps[0].day); assertEquals(today + 3, r.steps[1].day)
        // begun, with an undated step: the whole goes too, or it would stay on today's list
        val u = Moves.push(task(today, steps = listOf(Triple("а", false, today), Triple("б", false, 0))), today, today + 1)
        assertEquals(today + 1, u.day); assertTrue(book(u).todayList.isEmpty())
        // no steps: just the day, and the due date if asked
        val p = task(today, today)
        assertTrue(Moves.pastDue(p, today, today + 1))
        assertEquals(today, Moves.push(p, today, today + 1).deadline)
        val w = Moves.push(p, today, today + 1, withDue = true)
        assertEquals(today + 1, w.deadline); assertTrue(book(w).todayList.isEmpty())
        assertFalse(Moves.pastDue(task(today, today + 1), today, today + 1))
    }

    @Test fun stepsShiftOverTheWeekend() {
        val fri = d("2026-12-25")
        assertEquals(d("2026-12-28"), Moves.shift(fri, 1, week)); assertEquals(d("2026-12-29"), Moves.shift(fri, 2, week))
        assertEquals(fri + 7, Moves.shift(fri, 7, week)); assertEquals(fri + 2, Moves.shift(fri + 1, 1, week))
    }

    @Test fun oneTimeOfARepeatIsCalledOff() {
        val t = task(today).copy(repeat = "w", skips = "${today + 7},${today + 21}")
        val n = Moves.next(t, today, 5, works = week)!!
        assertEquals(today + 14, n.day); assertEquals("${today + 21}", n.skips)
        // overdue by weeks: skipping goes on to a date that isn't gone
        assertEquals(today + 3, Moves.next(task(today - 11).copy(repeat = "w"), today, 5, today, week)!!.day)
        assertEquals(null, Moves.next(task(today), today, 5, works = week))
    }

    @Test fun aStepCanBeTheHardest() {
        val t = task(today + 5, today + 9, listOf(Triple("звонок", false, today), Triple("письмо", false, today + 3))).copy(frog = today, frogStep = "звонок")
        val b = book(t)
        assertTrue(b.isFrog(t)); assertEquals("звонок", b.frogTitle); assertTrue(b.todayList.isEmpty())
        val done = t.withItems(t.items.map { it.first to (it.first == "звонок") })
        assertTrue(done.stepFrogEaten); assertFalse(t.stepFrogEaten)
        val after = book(done, s = Settings(stepFrogs = setOf(today)))
        assertEquals(null, after.frog); assertEquals(1, after.frogs); assertEquals(1, after.frogsIn(today, today))
        // the task stamped the same day isn't counted twice
        assertEquals(1, book(done.copy(done = 1, doneDay = today), s = Settings(stepFrogs = setOf(today))).frogs)
    }

    @Test fun anAnswerIsAskedAboutOnItsDay() {
        val ms = today * 86_400_000L + 12 * 3_600_000L
        val t = task().copy(waitFor = "Петров", nudge = ms)
        assertEquals(1, book(t).nudges.size); assertTrue(book(t, on = today - 2).nudges.isEmpty())
        val a = t.copy(answered = today, nudge = 0)
        assertTrue(book(a).waiting.isEmpty()); assertEquals(listOf(a), book(a).anytime)
    }
}
