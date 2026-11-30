package app.deskling

import app.deskling.data.Routine
import app.deskling.domain.Book
import app.deskling.domain.Repeat
import app.deskling.domain.Spread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Working days by date (#15) and the Watchman's «до понедельника» (#11). */
class WorkdaysTest {
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()
    private val monFri = Routine()

    @Test fun marksOverrideTheWeek() {
        // 2026-12-05 is a Saturday, 2026-12-07 a Monday
        val r = monFri.mark(d("2026-12-05"), true).mark(d("2026-12-07"), false)
        assertTrue(r.works(d("2026-12-05")))
        assertFalse(r.works(d("2026-12-07")))
        assertTrue(r.works(d("2026-12-08")))
        // marking a day back to the usual week leaves nothing behind
        val back = r.mark(d("2026-12-05"), false).mark(d("2026-12-07"), true)
        assertTrue(back.on.isEmpty() && back.off.isEmpty())
    }

    @Test fun repeatsFollowTheDates() {
        val r = monFri.mark(d("2026-12-05"), true).mark(d("2026-12-07"), false)
        // «on working days» from Friday: the Saturday shift, then Tuesday (Monday is off)
        assertEquals(d("2026-12-05"), Repeat.next("wd", d("2026-12-04"), r::works))
        assertEquals(d("2026-12-08"), Repeat.next("wd", d("2026-12-05"), r::works))
        // the first working day of the month when the 1st is taken off
        val off1 = monFri.mark(d("2026-12-01"), false)
        assertEquals(d("2026-12-02"), Repeat.firstFrom("mw:1", d("2026-11-30"), off1::works))
    }

    @Test fun nothingWorkedStillAnswers() {
        val none = Routine(workdays = emptySet())
        assertEquals(d("2026-12-01"), Repeat.next("wd", d("2026-11-30"), none::works))
    }

    @Test fun stepsSkipDaysOff() {
        val r = monFri.mark(d("2026-12-01"), false)
        val days = Spread.days(2, d("2026-11-30"), d("2026-12-02"), r::works)
        assertEquals(listOf(d("2026-11-30"), d("2026-12-02")), days)
    }

    @Test fun theWatchmanKnowsTheWeekend() {
        fun book(today: String, r: Routine = monFri) = Book(emptyList(), emptyList(), app.deskling.data.Settings(routine = r), d(today))
        val fri = book("2026-12-04")
        assertTrue(fri.restAhead)
        assertEquals(d("2026-12-07"), fri.nextWorkday())
        val thu = book("2026-12-03")
        assertFalse(thu.restAhead)
        // a Saturday shift: Friday leads straight to work
        assertFalse(book("2026-12-04", monFri.mark(d("2026-12-05"), true)).restAhead)
    }
}
