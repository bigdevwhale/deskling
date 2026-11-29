package app.deskling

import app.deskling.data.Settings
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Spread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** #10 steps with days, #8 two things at one hour. */
class StepsTest {
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()

    @Test fun aStepKeepsItsDayThroughEditsAndOrder() {
        val t = Task(title = "Экспертиза", created = 0).withItems(listOf("составить" to false, "подписать" to false), mapOf("подписать" to 20790L))
        assertEquals("0составить\n0{20790}подписать", t.checks)
        assertEquals(listOf("составить" to false, "подписать" to false), t.items)
        // reordered and one ticked: the day stays with its step
        val r = t.withItems(listOf("подписать" to true, "составить" to false))
        assertEquals(20790L, r.steps.first { it.text == "подписать" }.day)
        assertEquals(0L, r.steps.first { it.text == "составить" }.day)
    }

    @Test fun stepsSpreadOverWorkingDaysToTheDueDate() {
        // Friday 27 Nov to Wednesday 2 Dec, Mon–Fri: Fri, Mon, Tue, Wed – three steps: Fri, Mon/Tue, Wed
        val days = Spread.days(3, d("2026-11-27"), d("2026-12-02"), setOf(1, 2, 3, 4, 5)).map { LocalDate.ofEpochDay(it).toString() }
        assertEquals("2026-11-27", days.first()); assertEquals("2026-12-02", days.last())
        assertTrue(days[1] in listOf("2026-11-30", "2026-12-01"))
        assertEquals(5, Spread.days(5, d("2026-11-30"), d("2026-11-30"), setOf(1, 2, 3, 4, 5)).count { it == d("2026-11-30") })
    }

    @Test fun twoThingsAtOneHourClash() {
        val day = d("2026-11-30")
        val a = Task(id = 1, title = "Зал", created = 0, inbox = false, day = day, time = 12 * 60, estimate = 120)
        val b = Book(listOf(a), emptyList(), Settings(), day)
        val x = Task(id = 2, title = "Звонок", created = 0, inbox = false, day = day, time = 13 * 60)
        assertEquals(listOf(1L), b.clashes(x).map { it.id })
        assertEquals(14 * 60, b.freeFrom(x))
        assertTrue(b.clashes(x.copy(time = 14 * 60)).isEmpty())
        assertTrue(b.clashes(x.copy(time = -1)).isEmpty())
    }
}
