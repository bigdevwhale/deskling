package app.deskling

import app.deskling.domain.Lang
import app.deskling.domain.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ParseTest {
    /** Wednesday, 25 November 2026, noon. */
    private val t = LocalDate.of(2026, 11, 25).toEpochDay()
    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day).toEpochDay()
    private fun read(s: String) = Parse.read(s, t, 12 * 60)

    @Test fun weekdayAndTime() {
        Lang.ru = true
        val r = read("Позвонить заказчику в пятницу в 15:00")
        assertEquals("Позвонить заказчику", r.title)
        assertEquals(d(11, 27), r.day)
        assertEquals(15 * 60, r.time)
        assertEquals("calls", r.context)
    }

    @Test fun deadlineByTheFifteenth() {
        val r = read("Отчёт к 15-му ~3ч !")
        assertEquals("Отчёт", r.title)
        assertEquals(d(12, 15), r.deadline)
        assertEquals(180, r.estimate)
        assertTrue(r.important)
    }

    @Test fun shelfTillMarch() {
        val r = read("Заключение – напомнить в марте")
        assertEquals(d(3, 1, 2027), r.shelf)
        assertEquals(0L, r.day)
        assertEquals("Заключение", r.title)
    }

    @Test fun tripRange() {
        val r = read("Командировка в Казань 3–5 марта")
        assertTrue(r.trip)
        assertEquals(d(3, 3, 2027), r.day)
        assertEquals(d(3, 5, 2027), r.until)
        assertEquals("Командировка в Казань", r.title)
    }

    @Test fun tripOnlyWhenItIsTheTrip() {
        assertTrue(read("Командировка в Казань").trip)
        assertTrue(read("В командировку в Пермь").trip)
        assertTrue(!read("Оформить командировку Ивану").trip)
        assertTrue(!read("Отчёт по командировке").trip)
        assertTrue(!read("Book the trip for mum").trip)
    }

    @Test fun waitingAndFolder() {
        val r = read("Ждём ответа от Петрова #Ремонт")
        assertEquals("Петрова", r.waitFor)
        assertEquals("Ремонт", r.folder)
    }

    @Test fun repeatsAndRelative() {
        assertEquals("w", read("Планёрка каждый понедельник в 10").repeat)
        read("Отчёт клиенту раз в 2 недели").let { assertEquals("2w", it.repeat); assertEquals("Отчёт клиенту", it.title); assertEquals(t, it.day) }
        assertEquals(10 * 60, read("Планёрка каждый понедельник в 10").time)
        assertEquals(t + 1, read("купить бумагу завтра").day)
        assertEquals(t + 14, read("через 2 недели сдать акт").day)
        assertEquals(d(11, 30), read("сдать акт к понедельнику").deadline)
        assertEquals(0L, read("Настроить среду разработки").day)
        assertEquals("Настроить среду разработки", read("Настроить среду разработки").title)
    }

    @Test fun english() {
        val r = read("Call the client on Friday at 3pm")
        assertEquals(d(11, 27), r.day)
        assertEquals(15 * 60, r.time)
        assertEquals("Call the client", r.title)
        assertEquals(d(3, 1, 2027), read("The appraisal in March").shelf)
        assertEquals(d(12, 15), read("Report by the 15th").deadline)
    }

    @Test fun timeOnlyGoesToTodayOrTomorrow() {
        assertEquals(t, read("встреча в 16:30").day)
        assertEquals(t + 1, read("встреча в 9:00").day)
    }
}
