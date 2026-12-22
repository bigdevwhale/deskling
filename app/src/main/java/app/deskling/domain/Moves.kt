package app.deskling.domain

import app.deskling.data.Task

/** Moving work about: a day on with its steps (#51), all the steps at once (#49), the next time of a repeating task (#48). */
object Moves {
    /** [t]'s open steps set for [today] or left from before. */
    private fun due(t: Task, today: Long) = t.steps.filter { !it.done && it.day in 1..today }

    /** Whether moving [t] to [to] puts it (or a step that moves with it) past its due date (#51, #53). */
    fun pastDue(t: Task, today: Long, to: Long): Boolean = t.deadline in 1 until to || due(t, today).any { it.by in 1 until to }

    /**
     * [t] put off till [to]. With steps for today only they move, and the task keeps its day – unless something in it has no day of its own
     * and would hold the whole task on today's list. [withDue] takes the due dates that would be passed along.
     */
    fun push(t: Task, today: Long, to: Long, withDue: Boolean = false): Task {
        val moved = due(t, today)
        val names = moved.map { it.text }.toSet()
        var r = if (moved.isEmpty()) t else t.withItems(t.items, t.steps.associate { it.text to (if (!it.done && it.text in names) to else it.day) },
            bys = t.steps.associate { it.text to (if (withDue && !it.done && it.text in names && it.by in 1 until to) to else it.by) })
        val whole = moved.isEmpty() || (t.day in 1..today && (t.time >= 0 || r.steps.any { !it.done && it.day == 0L }))
        if (whole) r = r.copy(day = to, inbox = false, shelf = 0, someday = false,
            remind = if (t.remind > 0 && t.day > 0) t.remind + (to - t.day) * 86_400_000L else t.remind)
        if (withDue && t.deadline in 1 until to) r = r.copy(deadline = to)
        if (t.frog == today && (if (t.frogStep.isEmpty()) whole else t.frogStep in names)) r = r.copy(frog = 0, frogStep = "")
        return r
    }

    /** [day] moved [n] days on: whole weeks as they are, else a working day lands on a working day. */
    fun shift(day: Long, n: Int, works: (Long) -> Boolean): Long {
        if (n % 7 == 0 || !works(day)) return day + n
        var d = day
        repeat(n) { val from = d; do d++ while (!works(d) && d < from + 60) }
        return d
    }

    /**
     * The next copy of a repeating task: not on the dates called off (#48), nor before [after]. Steps, due dates and reminders move with it.
     * Null when it doesn't repeat (any more).
     */
    fun next(t: Task, today: Long, now: Long, after: Long = 0, works: (Long) -> Boolean): Task? {
        if (t.repeat.isEmpty()) return null
        val base = if (t.day > 0) t.day else if (t.deadline > 0) t.deadline else today
        // any rule (#9): every N days/weeks/months, chosen weekdays, a date or the nth weekday of the month, its first/last working day
        var n = Repeat.next(t.repeat, base, works) ?: return null
        val off = t.skipped
        while (n in off || n < after) n = Repeat.next(t.repeat, n, works)?.takeIf { it > n } ?: return null
        val shift = n - base
        fun on(d: Long) = if (d > 0) d + shift else 0
        return t.copy(id = 0, done = 0, doneDay = 0, frog = 0, frogStep = "", stage = 0, created = now, answered = 0,
            checks = t.withItems(t.items.map { it.first to false }, t.steps.associate { it.text to on(it.day) }, bys = t.steps.associate { it.text to on(it.by) }).checks,
            day = if (t.day > 0) n else 0, deadline = on(t.deadline), until = on(t.until), skips = off.filter { it > n }.sorted().joinToString(","),
            remind = if (t.remind > 0) t.remind + shift * 86_400_000L else 0, nudge = if (t.nudge > 0) t.nudge + shift * 86_400_000L else 0)
    }
}
