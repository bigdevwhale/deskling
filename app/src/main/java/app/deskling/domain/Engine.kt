package app.deskling.domain

import app.deskling.data.Folder
import app.deskling.data.Routine
import app.deskling.data.Settings
import app.deskling.data.Spent
import app.deskling.data.Task
import java.time.Instant
import java.time.LocalDate

/** How the staff grow: experience from work done. */
object Grow {
    /** Experience for the ranks 0 intern … 7 director. */
    val steps = intArrayOf(0, 60, 250, 700, 1600, 3500, 7000, 14000)
    val TOP = steps.size - 1
    /** The ranks that wear the golden glow. */
    const val GLOW = 5
    const val FOLDER = 150

    fun stage(xp: Int, hatched: Boolean): Int = if (!hatched) -1 else steps.indexOfLast { xp >= it }
    fun progress(xp: Int, stage: Int): Float = if (stage < 0) 0f else if (stage >= TOP) 1f
        else ((xp - steps[stage]).toFloat() / (steps[stage + 1] - steps[stage])).coerceIn(0f, 1f)

    fun name(stage: Int): String = when (stage) {
        -1 -> tr("Яйцо", "Egg"); 0 -> tr("Стажёр", "Intern"); 1 -> tr("Практикант", "Trainee"); 2 -> tr("Делопроизводитель", "Clerk")
        3 -> tr("Старший делопроизводитель", "Senior clerk"); 4 -> tr("Заведующий", "Head clerk"); 5 -> tr("Начальник отдела", "Head of department")
        6 -> tr("Советник", "Counsellor"); else -> tr("Директор", "Director")
    }
}

/** How a member of staff looks right now. */
enum class Mood { WORKING, HAPPY, CALM, MISSING, ASLEEP }

/** The office's level from all the experience together. */
object Level {
    fun need(n: Int) = 250 * n * (n + 1) / 2
    fun of(xp: Int): Int { var n = 0; while (xp >= need(n + 1)) n++; return n + 1 }
    fun progress(xp: Int): Float { val l = of(xp); val a = need(l - 1); val b = need(l); return ((xp - a).toFloat() / (b - a)).coerceIn(0f, 1f) }
    fun title(l: Int) = when {
        l <= 2 -> tr("Будка", "Booth"); l <= 5 -> tr("Конторка", "Little office"); l <= 9 -> tr("Контора", "Office")
        l <= 14 -> tr("Канцелярия", "Chancery"); l <= 19 -> tr("Управление", "Directorate"); else -> tr("Департамент", "Department")
    }
}

/** A phone calendar event that takes time out of a day (minutes after midnight). */
data class Ev(val day: Long, val from: Int, val to: Int, val title: String)

/** One part of a day in the Табель. */
data class Part(val kind: String, val title: String, val minutes: Int)

/** A day as the Clockmaker counts it: what is taken, what is free, and what is planned in it. */
class Sheet(val day: Long, val awake: Int, val parts: List<Part>, val free: Int, val planned: Int, val tasks: List<Task>, val left: Int) {
    val over get() = planned - (if (left >= 0) left else free)
    val fits get() = over <= 0
}

/** One of the staff: a post (Secretary, Courier…) or the clerk of a folder. */
class Member(val key: String, val kind: Kind, val name: String, val xp: Int, val stage: Int, val folder: Folder? = null, val shiny: Boolean = false) {
    val hatched get() = stage >= 0
    val progress get() = Grow.progress(xp, stage)
    val post get() = folder == null
}

/** The four trays on the desk: Eisenhower's matrix. */
enum class Tray { HOT, MAIN, PASS, BIN;
    val title get() = when (this) { HOT -> tr("Сейчас", "Now"); MAIN -> tr("В план", "Plan it"); PASS -> tr("Поручить", "Hand off"); BIN -> tr("Потом", "Later") }
    val hint get() = when (this) {
        HOT -> tr("срочно и важно", "urgent and important")
        MAIN -> tr("важно, не срочно", "important, not urgent")
        PASS -> tr("срочно, не важно", "urgent, not important")
        BIN -> tr("не срочно и не важно", "neither urgent nor important")
    }
    val prop get() = when (this) { HOT -> "prop_tray_hot"; MAIN -> "prop_tray_main"; PASS -> "prop_tray_pass"; BIN -> "prop_basket" }
    companion object { fun of(t: Task) = when { t.urgent && t.important -> HOT; t.important -> MAIN; t.urgent -> PASS; else -> BIN } }
}

/**
 * Everything worked out from the tasks, the folders and the settings, once per change. Nothing here is stored.
 * [nowMin] is the minute of the day; [events] the phone calendar's events by day, when the user lets us read them.
 */
class Book(val tasks: List<Task>, val folders: List<Folder>, val s: Settings, val today: Long, val nowMin: Int = 12 * 60,
           val events: Map<Long, List<Ev>> = emptyMap(), val spents: List<Spent> = emptyList(), val nowMs: Long = System.currentTimeMillis(),
           val memos: List<app.deskling.data.Memo> = emptyList()) {
    /** A folder's notes, the newest first (#42); a task's are those pinned to it. */
    fun memosOf(folderId: Long) = memos.filter { it.folderId == folderId }
    fun memosOn(taskId: Long) = memos.filter { it.taskId == taskId }
    val r: Routine get() = s.routine
    val byId = tasks.associateBy { it.id }
    val folderById = folders.associateBy { it.id }
    val open = tasks.filter { it.open && !it.dropped }
    val done = tasks.filter { !it.open && !it.dropped }

    // ---------- the lists ----------
    fun shelved(t: Task) = t.shelf > today
    fun returned(t: Task) = t.open && t.shelf in 1..today && t.day == 0L && !t.someday
    /**
     * Left behind: the due date has passed; or a step set for a day gone by isn't ticked; or the day has passed with no due date ahead (#18:
     * a task begun on Thursday with its steps laid out up to Wednesday isn't overdue on Monday while its steps keep up).
     */
    fun overdue(t: Task): Boolean {
        if (!t.open) return false
        if (t.deadline in 1 until today) return true
        if (t.steps.any { !it.done && it.by in 1 until today }) return true // a step past its own due date (#40)
        val dated = t.steps.filter { it.day > 0 }
        if (dated.isNotEmpty()) return dated.any { !it.done && it.day < today }
        if (t.deadline >= today) return false
        return t.day in 1 until today && t.lastDay < today
    }
    /** Today's list: planned for today or before (an unfinished trip too), due today or overdue, or just back from the shelf. */
    fun onToday(t: Task) = !t.inbox && !shelved(t) && !t.someday && ((t.day in 1..today && !rests(t)) || t.deadline in 1..today || returned(t))
    /**
     * Begun, but all that is left is laid out over the days ahead (#50): nothing to do on it today. A trip, a thing at an hour today
     * and the hardest task of the day stay in sight.
     */
    fun rests(t: Task): Boolean {
        if (!t.open || t.trip || isFrog(t) || (t.day == today && t.time >= 0)) return false
        val left = t.steps.filter { !it.done }
        return left.isNotEmpty() && left.all { it.day > today && it.by !in 1..today }
    }
    /** The day [t] comes up next: its own, or its nearest step's while it rests (#50). */
    fun comes(t: Task): Long = if (t.day in 1..today && rests(t)) t.steps.filter { !it.done }.minOf { it.day } else t.day
    fun hot(t: Task) = t.urgent && t.important
    /** The hardest thing today: the task, or its step not done yet (#47). */
    fun isFrog(t: Task): Boolean = t.frog == today && (t.frogStep.isEmpty() || (t.open && t.steps.any { it.text == t.frogStep && !it.done }))

    val inbox = open.filter { it.inbox }.sortedByDescending { it.created }
    val frog: Task? = tasks.filter { isFrog(it) && !it.dropped }.let { l -> l.firstOrNull { it.open } ?: l.firstOrNull() }
    /** What the hardest thing is called: the step's words when it's a step. */
    val frogTitle: String get() = frog?.let { it.frogStep.ifEmpty { it.title } } ?: ""
    private fun order(t: Task): Long = (if (isFrog(t)) 0L else 1L) * 10_000_000L +
        (if (overdue(t)) 0L else 1L) * 1_000_000L + (if (t.time >= 0) t.time.toLong() else 5000L) * 100L + (if (hot(t)) 0 else if (t.important) 1 else 2)
    val todayList = open.filter { onToday(it) }.sortedBy { order(it) }
    val doneToday = done.filter { it.doneDay == today }
    val overdueList = open.filter { overdue(it) && !it.inbox }
    val soon = open.filter { !it.inbox && !shelved(it) && !it.someday && !onToday(it) && (it.day > today || it.deadline > today || comes(it) > today) }
        .sortedBy { if (it.day > 0) comes(it) else it.deadline }
    val waiting = open.filter { it.awaits && !it.inbox }
    /** Those whose answer it is time to ask about (#52). */
    val nudges = waiting.filter { it.nudge > 0 && dayOf(it.nudge) <= today }
    val shelf = open.filter { shelved(it) }.sortedBy { it.shelf }
    val someday = open.filter { it.someday && !it.inbox }
    val anytime = open.filter { !it.inbox && it.day == 0L && it.deadline == 0L && !shelved(it) && !returned(it) && !it.someday && !it.awaits }
    val trips = open.filter { it.trip && it.lastDay >= today }.sortedBy { it.day }
    /** A trip on now or in the next three days: the suitcase stands by the desk. */
    val tripNear = trips.firstOrNull { it.day <= today + 3 }
    /** The open tasks in the trays (sorted, not put aside). */
    val trayTasks = open.filter { !it.inbox && !shelved(it) && !it.someday && !it.trip }
    fun tray(tr: Tray) = trayTasks.filter { Tray.of(it) == tr }.sortedBy { order(it) }

    fun on(day: Long) = open.filter { !it.inbox && (it.day == day || (it.trip && day in it.day..it.lastDay)) }
    fun deadlinesOn(day: Long) = open.filter { it.deadline == day }
    /** Steps of open tasks set for [day] and not ticked yet (#10): «подписать» from «Экспертиза». */
    fun stepsOn(day: Long): List<Pair<Task, app.deskling.data.Step>> = open.flatMap { t -> t.steps.filter { !it.done && it.day == day }.map { t to it } }
    /**
     * Tasks the same day whose hours overlap [t]'s (#8): each takes its «how long», an hour when not said.
     * A task with no hour clashes with nothing.
     */
    fun clashes(t: Task): List<Task> {
        if (t.day <= 0 || t.time < 0) return emptyList()
        val a = t.time; val a2 = a + span(t)
        return open.filter { o -> o.id != t.id && o.time >= 0 && !o.inbox && (o.day == t.day || (o.trip && t.day in o.day..o.lastDay)) && o.time < a2 && a < o.time + span(o) }
            .sortedBy { it.time }
    }
    /** The first hour from [t]'s on (in quarters) when it fits without a clash, or -1 past the evening. */
    fun freeFrom(t: Task): Int {
        var x = t.time
        while (x + span(t) <= 23 * 60) {
            val c = clashes(t.copy(time = x))
            if (c.isEmpty()) return x
            x = (c.maxOf { it.time + span(it) } + 14) / 15 * 15
        }
        return -1
    }
    private fun span(t: Task) = if (t.estimate > 0) t.estimate else 60
    /** Today's steps and the ones left from earlier days, oldest first. */
    val stepsDue: List<Pair<Task, app.deskling.data.Step>> get() = open.flatMap { t -> t.steps.filter { !it.done && (it.day in 1..today || it.by in 1..today) }.map { t to it } }
        .sortedBy { s -> if (isFrog(s.first) && s.first.frogStep == s.second.text) 0L else listOf(s.second.day, s.second.by).filter { it > 0 }.min() }
    fun folderOf(t: Task) = folderById[t.folderId]
    fun inFolder(f: Folder) = tasks.filter { it.folderId == f.id && !it.dropped }

    // ---------- tags ----------
    /** A task's tags: its own and its folder's («Клиент Иванов» is «клиенты», so are its tasks). */
    fun tags(t: Task): List<String> = (t.tagList + (folderById[t.folderId]?.tagList ?: emptyList())).distinctBy { it.lowercase() }
    fun hasTag(t: Task, tag: String) = tags(t).any { it.equals(tag, true) }
    /** Every tag in use, the most used first: to offer as one-tap buttons. */
    val allTags: List<String> by lazy {
        (folders.filter { it.closed == 0L }.flatMap { it.tagList } + open.flatMap { it.tagList }).groupBy { it.lowercase() }
            .entries.sortedByDescending { it.value.size }.map { it.value.first() }
    }
    /**
     * Every tag ever used, to pick from on a new task (#35): those on open tasks first, then the ones whose tasks are
     * all done – a tag doesn't vanish from the choice when its last task is finished.
     */
    val knownTags: List<String> by lazy {
        (allTags + (tasks.filter { !it.dropped }.sortedByDescending { it.id }.flatMap { it.tagList } + folders.flatMap { it.tagList })).distinctBy { it.lowercase() }
    }

    // ---------- the Табель ----------
    fun workday(day: Long) = r.works(day)
    /** The next working day after [day] (#11); none in the month ahead – simply the day after. */
    fun nextWorkday(day: Long = today): Long = (1..31L).map { day + it }.firstOrNull { workday(it) } ?: (day + 1)
    /** After today the work goes on: «завтра», «понедельник», «5 янв» – in the form the words below need. */
    private fun after(gen: Boolean): String {
        val n = nextWorkday()
        return when {
            n == today + 1 -> tr("завтра", "tomorrow")
            n - today <= 7 -> (LocalDate.ofEpochDay(n).dayOfWeek.value - 1).let { i ->
                tr((if (gen) listOf("понедельника", "вторника", "среды", "четверга", "пятницы", "субботы", "воскресенья")
                    else listOf("понедельник", "вторник", "среду", "четверг", "пятницу", "субботу", "воскресенье"))[i],
                    listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")[i]) }
            else -> fmtDayShort(n)
        }
    }
    /** «до завтра», «до понедельника», «до 5 янв» (English: «till tomorrow», «till Monday»). */
    val tillNext: String get() = tr("до ", "till ") + after(true)
    /** «на завтра», «на понедельник» (English: «for tomorrow», «for Monday»). */
    val forNext: String get() = tr("на ", "for ") + after(false)
    /** Days off (a weekend, a holiday) lie between today and the next working day. */
    val restAhead: Boolean get() = nextWorkday() > today + 1
    /** How long a task takes: its estimate, or what its steps say together, or the usual guess. */
    fun est(t: Task): Int { val sum = t.steps.sumOf { it.min }; return if (t.estimate > 0) maxOf(t.estimate, sum) else sum.takeIf { it > 0 } ?: r.guess }
    /** Minutes for each step (#21): its own, or an even share of what is left of the task's time after the steps that have their own. */
    fun stepMins(t: Task): Map<String, Int> {
        val st = t.steps
        if (st.isEmpty()) return emptyMap()
        val free = st.count { it.min == 0 }
        val each = if (free == 0) 0 else (est(t) - st.sumOf { it.min }).coerceAtLeast(0) / free
        return st.associate { it.text to if (it.min > 0) it.min else each }
    }
    /**
     * What a task asks of [day] (#21). Without steps – all of it. With steps – only the open ones that fall on that day: their own day,
     * a day gone by (today), or no day of their own when the task itself is on that day. Done steps are done work.
     */
    fun load(t: Task, day: Long): Int {
        val st = t.steps
        if (st.isEmpty()) return est(t)
        val share = stepMins(t)
        val taskOn = t.day == day || (day == today && onToday(t))
        return st.filter { s -> !s.done && (s.day == day || (day == today && s.day in 1 until today) || (s.day == 0L && taskOn)) }.sumOf { share[it.text] ?: 0 }
    }
    /** Open tasks with a step set for [day] (for today: or left from a day gone by). */
    private fun stepped(day: Long) = open.filter { t -> !t.inbox && t.steps.any { !it.done && (it.day == day || (day == today && it.day in 1 until today)) } }
    /** Put off past [day] or «someday»: it takes no hours that day (#25), though it may have a date or a step on it. */
    private fun aside(t: Task, day: Long) = t.someday || t.shelf > day
    /** The minutes [t] asks of today that are left from steps of days gone by (#25), to say so on the plan. */
    fun leftover(t: Task): Int { val share = stepMins(t); return t.steps.filter { !it.done && it.day in 1 until today }.sumOf { share[it.text] ?: 0 } }
    /** No time said for [t] anywhere: the usual guess stands in for it. */
    fun guessed(t: Task) = t.estimate <= 0 && t.steps.none { it.min > 0 }
    fun sheet(day: Long): Sheet {
        val awake = ((r.sleep - r.wake + 1440) % 1440).let { if (it == 0) 1440 else it }
        val wd = LocalDate.ofEpochDay(day).dayOfWeek.value
        val parts = ArrayList<Part>()
        if (r.meals > 0) parts += Part("meals", tr("Еда", "Meals"), r.meals)
        if (r.road > 0 && workday(day)) parts += Part("road", tr("Дорога", "Commute"), r.road)
        if (r.rest > 0) parts += Part("rest", tr("Отдых", "Rest"), r.rest)
        if (r.chores > 0) parts += Part("chores", tr("Дом", "Home"), r.chores)
        r.blocks.filter { wd in it.days }.forEach { parts += Part("block", it.title, it.minutes) }
        val ev = merged(events[day].orEmpty())
        if (ev > 0) parts += Part("event", tr("Встречи", "Meetings"), ev)
        val taken = parts.sumOf { it.minutes }
        val free = (awake - taken).coerceAtLeast(0)
        val list = if (day < today) done.filter { it.doneDay == day } else (on(day).filter { day != today || !rests(it) } + (if (day == today) open.filter { onToday(it) && it.day != today } else emptyList()) + stepped(day)).filter { !aside(it, day) }
        val planned = list.distinctBy { it.id }.filter { !it.trip }.sumOf { if (day < today) est(it) else load(it, day) }
        // today: only what is left of the waking day, in proportion
        val left = if (day != today) -1 else {
            val gone = ((nowMin - r.wake).coerceIn(0, awake)).toFloat() / awake
            (free * (1 - gone)).toInt()
        }
        return Sheet(day, awake, parts, free, planned, list.distinctBy { it.id }, left)
    }
    private fun merged(l: List<Ev>): Int {
        val w0 = r.wake; val w1 = if (r.sleep > r.wake) r.sleep else 1440
        val iv = l.map { maxOf(it.from, w0) to minOf(it.to, w1) }.filter { it.second > it.first }.sortedBy { it.first }
        var sum = 0; var cur = -1 to -1
        for (p in iv) { if (p.first > cur.second) { if (cur.second > cur.first) sum += cur.second - cur.first; cur = p } else cur = cur.first to maxOf(cur.second, p.second) }
        if (cur.second > cur.first) sum += cur.second - cur.first
        return sum
    }

    /**
     * What to move to make [day] fit: the least pressing tasks without a set time go to the nearest days with room.
     * Returns (task, new day) pairs; nothing hot, timed, or a trip is moved.
     */
    fun unload(day: Long): List<Pair<Task, Long>> {
        val sh = sheet(day); var over = sh.over
        if (over <= 0) return emptyList()
        // a task whose steps keep their own days doesn't move as a whole
        val movable = sh.tasks.filter { it.open && !hot(it) && it.time < 0 && !it.trip && !isFrog(it) && it.deadline != day && it.steps.none { s -> s.day > 0 } }
            .sortedWith(compareBy<Task> { if (it.important) 1 else 0 }.thenByDescending { it.created })
        val room = HashMap<Long, Int>()
        val out = ArrayList<Pair<Task, Long>>()
        for (t in movable) {
            if (over <= 0) break
            var d = day + 1
            while (d <= day + 21) {
                if (workday(d) || !workday(day)) {
                    val free = room.getOrPut(d) { sheet(d).let { it.free - it.planned } }
                    val need = load(t, day); if (free >= need && (t.deadline == 0L || d <= t.deadline)) { room[d] = free - need; out += t to d; over -= need; break }
                }
                d++
            }
        }
        return out
    }

    // ---------- what was done, day by day ----------
    private fun minuteOf(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).let { it.hour * 60 + it.minute }
    val doneByDay: Map<Long, List<Task>> = done.groupBy { it.doneDay }
    val firstDay: Long = minOf(tasks.minOfOrNull { dayOf(it.created) } ?: today, folders.minOfOrNull { it.since } ?: today)

    /** [t] has steps laid out past [d]: going on after that day isn't being left behind (#50). */
    private fun ahead(t: Task, d: Long) = t.steps.any { it.day > d }
    /** Days nothing was left behind and the work fit the free hours. */
    val honest: Set<Long> = run {
        val out = HashSet<Long>()
        val last = if (nowMin >= r.close) today else today - 1
        for ((d, l) in doneByDay) {
            if (d > last || d < firstDay) continue
            val left = open.any { it.day == d && !it.trip && !it.off && !ahead(it, d) } || tasks.any { it.dropped.not() && it.done > 0 && it.day == d && it.doneDay > d && !ahead(it, d) }
            if (left) continue
            if (l.filter { !it.trip && !it.off }.sumOf { est(it) } <= sheet(d).free) out += d
        }
        out
    }
    /** Workdays the work stopped by closing time. */
    val onTime: Set<Long> = doneByDay.filter { (d, l) -> workday(d) && (d < today || nowMin >= r.close) && l.none { !it.off && minuteOf(it.done) >= r.close } }.keys
    /** Days off with no work at all (in weeks when there was work). */
    val freeWeekends: Int = run {
        var n = 0; var d = weekStart(firstDay)
        while (d < today) { if (!workday(d) && doneByDay[d]?.all { it.off } != false && (1..6).any { doneByDay[d - it] != null }) n++; d++ }
        n
    }
    fun frogEaten(t: Task) = t.frog > 0 && t.frogStep.isEmpty() && t.doneDay == t.frog
    /** The hardest things done from [from] to [to]: tasks, and steps of longer ones (#47). */
    fun frogsIn(from: Long, to: Long) = doneIn(from, to).count { frogEaten(it) } + s.stepFrogs.count { it in from..to }
    val frogs = done.count { frogEaten(it) } + s.stepFrogs.size
    val calls = done.count { "calls" in it.contexts }
    val early = done.count { minuteOf(it.done) < 10 * 60 }
    val big = done.count { it.estimate >= 120 }
    val tripsDone = done.count { it.trip }
    val delegatedDone = done.count { it.waitFor.isNotBlank() }
    /** Overtime (#28): after closing on a working day, or on a day off. */
    private fun late(ms: Long): Boolean = !workday(dayOf(ms)) || minuteOf(ms) >= r.close
    // a task off the clock (#34) is not overtime: an evening talk is what it is
    val overDone: Int = done.count { it.done > 0 && !it.off && late(it.done) }
    /** Right now is overtime and something is being done: the stopwatch runs, or a task was just stamped. */
    val overtimeNow: Boolean get() = (!workday(today) || nowMin >= r.close) && (running?.let { sp -> byId[sp.taskId]?.off != true } ?: false || doneToday.any { !it.off && late(it.done) })
    val archiveDone = done.count { it.shelf > 0 || it.someday }
    val estimated = done.count { it.estimate > 0 }
    val foldersClosed = folders.count { it.closed > 0 }

    /** Workdays in a row with something done, ending today or the last workday. */
    val streak: Int = run {
        var d = today; var n = 0
        if (doneByDay[d] == null) d--
        var guard = 0
        while (guard++ < 2000) {
            if (!workday(d)) { if (doneByDay[d] != null) n++; d--; continue }
            if (doneByDay[d] == null) break
            n++; d--
        }
        n
    }

    // ---------- the stopwatch and the time sheet ----------
    val running: Spent? = spents.lastOrNull { it.running }
    fun mins(sp: Spent) = sp.minutes(nowMs)
    fun dayOfSpent(sp: Spent) = dayOf(sp.start)
    fun spentOn(t: Task) = spents.filter { it.taskId == t.id }.sumOf { mins(it) }
    fun spentIn(from: Long, to: Long) = spents.filter { dayOfSpent(it) in from..to }
    val trackedMin: Int by lazy { spents.sumOf { mins(it) } }
    private val overMin: Int by lazy { spents.filter { late(it.start) && byId[it.taskId]?.off != true }.sumOf { mins(it) } }
    private val folderMin: Map<Long, Int> by lazy { spents.groupBy { it.folderId }.mapValues { (_, l) -> l.sumOf { mins(it) } } }
    /** The stages already used for a client, the latest first; [folder] 0 – all. */
    fun phases(folder: Long): List<String> = spents.filter { (folder == 0L || it.folderId == folder) && it.phase.isNotBlank() }
        .sortedByDescending { it.start }.map { it.phase }.distinct()
    fun runningFor(t: Task) = running?.taskId == t.id

    // ---------- the staff ----------
    fun xp(t: Task): Int = 10 + minOf(t.estimate, 240) / 10 + (if (frogEaten(t)) 10 else 0) + (if (t.deadline > 0 && t.doneDay <= t.deadline) 5 else 0)

    private fun postXp(id: String): Pair<Int, Boolean> = when (id) {
        "secretary" -> done.sumOf { xp(it) } + s.briefs.size * 5 to true
        "courier" -> delegatedDone * 15 + tasks.count { it.waitFor.isNotBlank() } * 3 to tasks.any { it.waitFor.isNotBlank() }
        "archivist" -> archiveDone * 15 + tasks.count { it.shelf > 0 || it.someday } * 3 to tasks.any { it.shelf > 0 || it.someday }
        "clockmaker" -> honest.size * 30 + estimated * 3 + trackedMin / 10 to (tasks.any { it.estimate > 0 } || spents.isNotEmpty())
        "accountant" -> s.reviews.size * 60 + stampsEarned * 8 to s.reviews.isNotEmpty()
        "watchman" -> onTime.size * 20 + freeWeekends * 15 to onTime.isNotEmpty()
        "nightguard" -> overDone * 12 + overMin / 6 to (overDone > 0 || overMin > 0)
        else -> 0 to false
    }

    val posts: List<Member> by lazy {
        Staff.posts.map { k ->
            val (x, h) = postXp(k.id)
            Member("post:${k.id}", k, s.names[k.id] ?: k.defaultName, x, Grow.stage(x, h), shiny = k.id in s.shiny)
        }
    }
    val clerks: List<Member> by lazy {
        folders.map { f ->
            val l = inFolder(f).filter { !it.open }
            val worked = folderMin[f.id] ?: 0
            // ten experience an hour of tracked work
            val x = l.sumOf { xp(it) } + worked / 6 + (if (f.closed > 0) Grow.FOLDER else 0)
            Member("folder:${f.id}", Staff.of(f.species) ?: Staff.clerks[0], f.name, x, Grow.stage(x, l.isNotEmpty() || f.closed > 0 || worked > 0), f, f.shiny)
        }
    }
    val staff: List<Member> get() = posts + clerks
    fun member(key: String) = staff.firstOrNull { it.key == key }
    val secretary get() = posts[0]
    val totalXp: Int by lazy { staff.sumOf { it.xp } }
    val level: Int by lazy { Level.of(totalXp) }

    /** Office hours: before opening and after closing the staff sleep (the Watchman doesn't). */
    val night get() = nowMin >= r.close + 60 || nowMin < r.open - 60 || !workday(today) && nowMin >= 21 * 60
    fun mood(m: Member): Mood {
        if (m.kind.id == "watchman") return if (night || nowMin >= r.close) Mood.WORKING else Mood.CALM
        // the night guard sleeps by day and is on his round after closing and at the weekend
        if (m.kind.id == "nightguard") return if (night || nowMin >= r.close || !workday(today)) Mood.WORKING else Mood.ASLEEP
        val f = m.folder
        // the one whose client is on the clock is at work, whatever the hour
        running?.let { r -> if ((f != null && r.folderId == f.id) || (f == null && m.kind.id == "clockmaker")) return Mood.WORKING }
        if (night) return Mood.ASLEEP
        val busy = when {
            f != null -> doneToday.any { it.folderId == f.id }
            m.kind.id == "secretary" -> doneToday.isNotEmpty()
            m.kind.id == "courier" -> doneToday.any { it.waitFor.isNotBlank() }
            m.kind.id == "archivist" -> doneToday.any { it.shelf > 0 || it.someday }
            m.kind.id == "clockmaker" -> doneToday.any { it.estimate > 0 }
            else -> false
        }
        if (busy) return Mood.HAPPY
        if (f != null && f.closed == 0L && inFolder(f).any { overdue(it) }) return Mood.MISSING
        return when (m.kind.id) {
            "secretary" -> if (inbox.isNotEmpty() || todayList.isNotEmpty()) Mood.WORKING else Mood.CALM
            "courier" -> if (waiting.isNotEmpty()) Mood.WORKING else Mood.CALM
            "archivist" -> if (open.any { returned(it) }) Mood.WORKING else Mood.CALM
            "clockmaker" -> if (!sheet(today).fits) Mood.WORKING else Mood.CALM
            else -> if (f != null && open.any { it.folderId == f.id && onToday(it) }) Mood.WORKING else Mood.CALM
        }
    }

    /** Who stands in the office: the Secretary, the posts that have hatched (eggs on the shelf), the clerks of open folders. */
    val onStage: List<Member> by lazy {
        val p = posts.filter { it.hatched }
        val c = clerks.filter { it.folder?.closed == 0L }.sortedByDescending { m -> inFolder(m.folder!!).maxOfOrNull { maxOf(it.done, it.created) } ?: 0L }
        (p + c).take(9)
    }

    // ---------- paperclips ----------
    val stamps: List<Stamp> by lazy { Stamps.earned(this) }
    private val stampsEarned: Int get() = Stamps.earnedCount(this)
    val earned: Int by lazy { done.size * 2 + frogs * 5 + honest.size * 5 + s.briefs.size * 3 + s.reviews.size * 10 + onTime.size * 2 + s.bonus + stamps.size * 5 + trackedMin / 30 }
    val clips: Int get() = earned - s.spent

    val week = weekStart(today)
    fun doneIn(from: Long, to: Long) = done.filter { it.doneDay in from..to }
    val reviewDue get() = week !in s.reviews && LocalDate.ofEpochDay(today).dayOfWeek.value >= 5
    val briefDue get() = today !in s.briefs && workday(today) && nowMin >= r.open - 120 && nowMin < r.close
}
