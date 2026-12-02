package app.deskling

import app.deskling.data.Routine
import app.deskling.data.Settings
import app.deskling.data.Task
import app.deskling.data.mergeEdits
import app.deskling.domain.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Overdue by the due date and the steps (#18), a day's share of a task (#21), shift cycles (#23), edits kept on top of other changes (#22). */
class DecemberTest {
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()
    private fun book(today: String, vararg t: Task, r: Routine = Routine()) = Book(t.toList(), emptyList(), Settings(routine = r), d(today))
    private fun task(id: Long = 1, day: String? = null, deadline: String? = null, estimate: Int = 0) =
        Task(id = id, title = "КО СКРУ-2", created = 0, inbox = false, day = day?.let { d(it) } ?: 0, deadline = deadline?.let { d(it) } ?: 0, estimate = estimate)

    @Test fun stepsKeepUpSoNotOverdue() {
        // the screenshot of #18: begun on the 27th, due on the 3rd, the first two steps done, the rest set for tomorrow
        val t = task(day = "2026-11-27", deadline = "2026-12-03", estimate = 120).withItems(
            listOf("Составить" to true, "Отправить на согласование" to true, "Распечатать" to false, "Подписать" to false),
            days = mapOf("Составить" to d("2026-11-27"), "Отправить на согласование" to d("2026-11-27"), "Распечатать" to d("2026-12-02"), "Подписать" to d("2026-12-02")))
        assertFalse(book("2026-12-01", t).overdue(t))
        // a step left behind is
        assertTrue(book("2026-12-03", t).overdue(t))
        // the due date passed is
        assertTrue(book("2026-12-04", t).overdue(t))
    }

    @Test fun aDueDateAheadIsNotOverdue() {
        val t = task(day = "2026-11-27", deadline = "2026-12-03")
        assertFalse(book("2026-12-01", t).overdue(t))
        val plain = task(day = "2026-11-27")
        assertTrue(book("2026-12-01", plain).overdue(plain))
    }

    @Test fun aDayCountsOnlyItsOwnSteps() {
        // three hours of work over the days, today only a quarter of an hour of it (#21)
        val t = task(day = "2026-12-01", deadline = "2026-12-04", estimate = 180).withItems(
            listOf("Позвонить" to false, "Написать" to false, "Сдать" to false),
            days = mapOf("Позвонить" to d("2026-12-01"), "Написать" to d("2026-12-02"), "Сдать" to d("2026-12-04")),
            mins = mapOf("Позвонить" to 15))
        val b = book("2026-12-01", t)
        assertEquals(15, b.load(t, d("2026-12-01")))
        // the rest share what's left: (180 - 15) / 2
        assertEquals(82, b.load(t, d("2026-12-02")))
        assertEquals(15, b.sheet(d("2026-12-01")).planned)
        assertEquals(82, b.sheet(d("2026-12-02")).planned)
        assertEquals(82, b.sheet(d("2026-12-04")).planned)
        // a task without steps still asks for all of it
        val whole = task(id = 2, day = "2026-12-01", estimate = 60)
        assertEquals(60, book("2026-12-01", whole).load(whole, d("2026-12-01")))
    }

    @Test fun stepMinutesSurviveTheText() {
        val t = task().withItems(listOf("a" to false, "b" to true), days = mapOf("a" to 20790L), mins = mapOf("a" to 45, "b" to 10))
        assertEquals(listOf(Triple("a", 20790L, 45), Triple("b", 0L, 10)), t.steps.map { Triple(it.text, it.day, it.min) })
        // ticking keeps them
        val ticked = t.withItems(t.items.map { it.first to true })
        assertEquals(45, ticked.steps[0].min)
        // the steps' minutes make the estimate when there is none
        assertEquals(55, book("2026-12-01", t).est(t))
    }

    @Test fun shiftsFollowTheCycle() {
        // day, night, sleeping off, day off – the cycle starting on Tuesday the 1st
        val r = Routine(shift = "dns-", shiftFrom = d("2026-12-01"))
        assertEquals(listOf(true, true, false, false, true, true), (0..5).map { r.works(d("2026-12-01") + it) })
        assertEquals('n', r.shiftOn(d("2026-11-30") + 6))
        // before the cycle's first day too
        assertFalse(r.works(d("2026-11-30")))
        // taken up on the 1st: the days before keep the usual week (Monday the 30th was worked)
        val since = r.copy(shiftSince = d("2026-12-01"))
        assertTrue(since.works(d("2026-11-30")))
        assertEquals(null, since.shiftOn(d("2026-11-30")))
        assertTrue(since.works(d("2026-12-02")))
        // a date marked by hand still wins, and a mark that repeats the cycle is dropped
        val m = r.mark(d("2026-12-03"), true)
        assertTrue(m.works(d("2026-12-03")))
        assertTrue(m.mark(d("2026-12-03"), false).on.isEmpty())
    }

    @Test fun editsGoOnTopOfOtherChanges() {
        val was = task(day = "2026-12-01")
        // the frog was named and the stopwatch moved it to «in work» while the form was open
        val now = was.copy(frog = d("2026-12-01"), stage = 1)
        val edited = was.copy(title = "Новое название")
        val m = mergeEdits(was, edited, now)
        assertEquals("Новое название", m.title)
        assertEquals(d("2026-12-01"), m.frog)
        assertEquals(1, m.stage)
    }

    @Test fun thePlanCountsWhatItShows() {
        // #25: 5 h 10 min of today's steps, yet the briefing said two hours more
        val today = d("2026-12-02")
        val a = task(id = 1, day = "2026-12-02").withItems(listOf("Смета" to false), mins = mapOf("Смета" to 120))
        // put off till Friday, though it was set for today – takes no hours today
        val shelved = task(id = 2, day = "2026-12-02", estimate = 60).copy(shelf = d("2026-12-04"))
        val someday = task(id = 3, day = "2026-12-02", estimate = 60).copy(someday = true)
        // set for Friday, with a step for today: today's work, and the plan lists it
        val later = task(id = 4, day = "2026-12-04").withItems(listOf("Позвонить" to false, "Сдать" to false),
            days = mapOf("Позвонить" to today, "Сдать" to d("2026-12-04")), mins = mapOf("Позвонить" to 30, "Сдать" to 60))
        val b = book("2026-12-02", a, shelved, someday, later)
        val sh = b.sheet(today)
        assertEquals(150, sh.planned)
        assertEquals(setOf(1L, 4L), sh.tasks.map { it.id }.toSet())
        // what the bar shows adds up to the hours said
        assertEquals(sh.planned, sh.tasks.sumOf { b.load(it, today) })
        // a step left from yesterday is today's too, and said so
        val behind = task(id = 5, day = "2026-12-01").withItems(listOf("Черновик" to false), days = mapOf("Черновик" to d("2026-12-01")), mins = mapOf("Черновик" to 40))
        assertEquals(40, book("2026-12-02", behind).leftover(behind))
        assertTrue(book("2026-12-02", task(id = 6, day = "2026-12-02")).guessed(task(id = 6, day = "2026-12-02")))
    }
}
