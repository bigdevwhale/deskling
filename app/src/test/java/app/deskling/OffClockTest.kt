package app.deskling

import app.deskling.data.Settings
import app.deskling.data.Task
import app.deskling.domain.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Off the clock (#34): an evening talk is neither overtime nor a late evening; a tag stays to pick when its tasks are done (#35). */
class OffClockTest {
    private val mon = LocalDate.of(2026, 12, 7)
    private fun ms(d: LocalDate, h: Int) = d.atTime(h, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun done(title: String, d: LocalDate, h: Int, off: Boolean = false, tags: String = "") =
        Task(id = h.toLong() + d.toEpochDay() * 100, title = title, created = ms(d, 8), inbox = false, day = d.toEpochDay(), done = ms(d, h), doneDay = d.toEpochDay(), off = off, tags = tags)
    private fun book(vararg t: Task) = Book(t.toList(), emptyList(), Settings(), mon.plusDays(1).toEpochDay(), 12 * 60)

    @Test fun eveningTalkIsNotOvertime() {
        val b = book(done("Отчёт", mon, 11), done("Презентация книги", mon, 20, off = true))
        assertTrue(mon.toEpochDay() in b.onTime)
        assertEquals(0, b.overDone)
    }

    @Test fun eveningWorkStillIs() {
        val b = book(done("Отчёт", mon, 11), done("Правки", mon, 20))
        assertTrue(mon.toEpochDay() !in b.onTime)
        assertEquals(1, b.overDone)
    }

    @Test fun doneTagsStayToPick() {
        val b = book(done("Пост", mon, 11, tags = "продвижение"))
        assertTrue(b.allTags.isEmpty())
        assertEquals(listOf("продвижение"), b.knownTags)
    }
}
