package app.deskling.domain

import java.time.LocalDate

/**
 * Lays a task's steps out over the days up to its due date (#10): «составить экспертизу» today, «подписать и
 * отправить» on Monday, «получить подтверждение» the day after. Working days only (any day if there are none
 * in the stretch); the first step on [from], the last on [to], the rest spread evenly between them; with more
 * steps than days some days get two.
 */
object Spread {
    fun days(n: Int, from: Long, to: Long, workdays: Set<Int>): List<Long> = days(n, from, to) { LocalDate.ofEpochDay(it).dayOfWeek.value in workdays }

    fun days(n: Int, from: Long, to: Long, works: (Long) -> Boolean): List<Long> {
        if (n <= 0) return emptyList()
        val end = maxOf(from, to)
        val all = (from..end).toList()
        val work = all.filter(works).ifEmpty { all }
        if (n == 1) return listOf(work.last())
        return (0 until n).map { i -> work[Math.round(i * (work.size - 1).toDouble() / (n - 1)).toInt()] }
    }
}
