package app.deskling

import app.deskling.domain.Lang
import app.deskling.domain.Repeat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** #9: any repeat rule – and the first/last working day of the month the issue asked for. */
class RepeatTest {
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()
    private fun n(code: String, from: String, wd: Set<Int> = setOf(1, 2, 3, 4, 5)) = Repeat.next(code, d(from), wd)?.let { LocalDate.ofEpochDay(it).toString() }

    @Test fun firstAndLastWorkingDayOfTheMonth() {
        assertEquals("2026-12-01", n("mw:1", "2026-11-03"))      // Dec 1 2026 is a Tuesday
        assertEquals("2027-01-01", n("mw:1", "2026-12-01"))      // Jan 1 2027 is a Friday
        assertEquals("2026-11-30", n("mw:-1", "2026-11-03"))     // Nov 30 is a Monday
        assertEquals("2027-01-29", n("mw:-1", "2026-12-31"))     // Jan 31 2027 is a Sunday → Friday 29th
        // a four-day week, Monday to Thursday
        assertEquals("2027-01-28", n("mw:-1", "2026-12-31", setOf(1, 2, 3, 4)))
    }

    @Test fun everyN() {
        assertEquals("2026-12-02", n("n:3:d", "2026-11-29"))
        assertEquals("2026-12-13", n("n:2:w", "2026-11-29"))
        assertEquals("2027-02-28", n("n:3:m", "2026-11-30"))
    }

    @Test fun weekdays() {
        assertEquals("2026-12-02", n("wk:1,3,5", "2026-11-30"))  // Mon → Wed
        assertEquals("2026-12-07", n("wk:1,3,5", "2026-12-04"))  // Fri → next Mon
        assertEquals("2026-12-14", n("wk:2:1", "2026-11-30"))    // every other Monday
    }

    @Test fun datesAndNthWeekdays() {
        assertEquals("2026-12-15", n("md:15", "2026-11-15"))
        assertEquals("2027-02-28", n("md:31", "2027-01-31"))     // past the end – the last day
        assertEquals("2026-12-31", n("md:-1", "2026-11-30"))
        assertEquals("2026-12-09", n("mn:2:3", "2026-11-11"))    // 2nd Wednesday
        assertEquals("2026-12-25", n("mn:-1:5", "2026-11-27"))   // last Friday
    }

    @Test fun firstFromAndDays() {
        assertEquals(d("2026-12-01"), Repeat.firstFrom("mw:1", d("2026-11-29")))
        assertEquals(d("2026-11-30"), Repeat.firstFrom("wk:1", d("2026-11-30")))
        assertEquals(listOf("2026-12-01", "2027-01-01", "2027-02-01"),
            Repeat.days("mw:1", d("2026-12-01"), d("2026-12-01"), d("2027-02-28")).map { LocalDate.ofEpochDay(it).toString() })
    }

    @Test fun plainWords() {
        Lang.ru = true
        assertEquals("каждые 3 дня", Repeat.name("n:3:d"))
        assertEquals("каждую неделю", Repeat.name("n:1:w"))
        assertEquals("по пн, ср, пт", Repeat.name("wk:1,3,5"))
        assertEquals("во вторую среду месяца", Repeat.name("mn:2:3"))
        assertEquals("в последнюю пятницу месяца", Repeat.name("mn:-1:5"))
        assertEquals("в первый рабочий день месяца", Repeat.name("mw:1"))
    }
}
