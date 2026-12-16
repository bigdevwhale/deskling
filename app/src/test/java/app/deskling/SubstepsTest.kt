package app.deskling

import app.deskling.data.Settings
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Quests
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** #40 a step's own due date, #45 how far a quest has got. */
class SubstepsTest {
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()

    @Test fun aStepKeepsItsDueDateWithItsDayAndMinutes() {
        val t = Task(title = "Отчёт", created = 0).withItems(listOf("смета" to false, "сдать" to false), mapOf("смета" to 20790L), mapOf("смета" to 30), mapOf("смета" to 20792L))
        assertEquals("0{20790}<30>[20792]смета\n0сдать", t.checks)
        val s = t.steps.first()
        assertEquals("смета", s.text); assertEquals(20790L, s.day); assertEquals(30, s.min); assertEquals(20792L, s.by)
        // ticked and reordered: the due date stays with its step
        val r = t.withItems(listOf("сдать" to false, "смета" to true))
        assertEquals(20792L, r.steps.first { it.text == "смета" }.by)
    }

    @Test fun aLateStepMakesTheTaskLateAndShowsInToday() {
        val today = d("2026-12-16")
        val t = Task(id = 1, title = "Отчёт", created = 0, inbox = false, deadline = today + 10)
            .withItems(listOf("смета" to false, "сдать" to false), bys = mapOf("смета" to today - 1))
        val b = Book(listOf(t), emptyList(), Settings(), today)
        assertTrue(b.overdue(t))
        assertEquals(listOf("смета"), b.stepsDue.map { it.second.text })
        // done, it no longer burns
        val ok = t.withItems(listOf("смета" to true, "сдать" to false))
        assertFalse(Book(listOf(ok), emptyList(), Settings(), today).overdue(ok))
    }

    @Test fun aCountableQuestSaysHowFarItHasGot() {
        val today = d("2026-12-16")
        val done = (1..2).map { Task(id = it.toLong(), title = "$it", created = 0, inbox = false, done = 1, doneDay = today) }
        val b = Book(done, emptyList(), Settings(), today)
        val q = Quests.every.first { it.id == "done3" }
        assertEquals(2, Quests.progress(q, b)); assertFalse(Quests.isDone(q, b))
        assertNull(Quests.progress(Quests.every.first { it.id == "review" }, b))
    }
}
