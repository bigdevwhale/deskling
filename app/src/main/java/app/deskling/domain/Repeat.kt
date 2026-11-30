package app.deskling.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * How a task repeats (#9), as a short code in Task.repeat:
 *  - "d", "wd", "w", "2w", "m", "y" – the old ones: daily, workdays, weekly, every two weeks, monthly, yearly;
 *  - "n:3:d" / "n:2:w" / "n:3:m" / "n:2:y" – every N days, weeks, months or years;
 *  - "wk:1,3,5" – on these weekdays (1 Monday … 7 Sunday), "wk:2:1,4" the same every 2nd week;
 *  - "md:15" – on that date of every month (past the month's end – its last day), "md:-1" the last day;
 *  - "mn:2:3" – the 2nd Wednesday of every month, "mn:-1:5" the last Friday;
 *  - "mw:1" / "mw:-1" – the first / the last working day of the month (the user's own working days).
 * [next] gives the day after [from] the task comes again; working days come from the settings.
 */
object Repeat {
    private val monFri = setOf(1, 2, 3, 4, 5)

    /** The usual week as a test of a day; none chosen counts as Monday to Friday. */
    fun weekly(workdays: Set<Int>): (Long) -> Boolean { val wds = workdays.ifEmpty { monFri }; return { LocalDate.ofEpochDay(it).dayOfWeek.value in wds } }

    fun next(code: String, from: Long, workdays: Set<Int> = monFri): Long? = next(code, from, weekly(workdays))
    fun firstFrom(code: String, day: Long, workdays: Set<Int> = monFri): Long = firstFrom(code, day, weekly(workdays))
    fun days(code: String, day: Long, from: Long, to: Long, workdays: Set<Int> = monFri, limit: Int = 400): List<Long> = days(code, day, from, to, weekly(workdays), limit)

    /** [works] tells a working day by its date (#15: the usual week plus the dates marked by hand). */
    fun next(code: String, from: Long, works: (Long) -> Boolean): Long? {
        val d = LocalDate.ofEpochDay(from)
        // nothing worked for a year (every date marked off) – the usual Monday to Friday rather than no answer
        val anyWork by lazy { (1..366L).any { works(from + it) } }
        fun workday(x: LocalDate) = if (anyWork) works(x.toEpochDay()) else x.dayOfWeek.value in monFri
        val p = code.split(':')
        return when (p[0]) {
            "" -> null
            "d" -> from + 1
            "wd" -> { var x = d.plusDays(1); while (!workday(x)) x = x.plusDays(1); x.toEpochDay() }
            "w" -> from + 7
            "2w" -> from + 14
            "m" -> d.plusMonths(1).toEpochDay()
            "y" -> d.plusYears(1).toEpochDay()
            "n" -> {
                val n = p.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: return null
                when (p.getOrNull(2)) {
                    "d" -> from + n; "w" -> from + 7L * n
                    "m" -> d.plusMonths(n.toLong()).toEpochDay(); "y" -> d.plusYears(n.toLong()).toEpochDay(); else -> null
                }
            }
            "wk" -> {
                val every = if (p.size >= 3) p[1].toIntOrNull()?.coerceAtLeast(1) ?: 1 else 1
                val days = (if (p.size >= 3) p[2] else p.getOrNull(1).orEmpty()).split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()
                if (days.isEmpty()) return null
                // the rest of this week first, then the chosen days of the week [every] weeks on
                var x = d.plusDays(1)
                while (x.dayOfWeek != DayOfWeek.MONDAY) { if (x.dayOfWeek.value in days) return x.toEpochDay(); x = x.plusDays(1) }
                x = x.plusWeeks((every - 1).toLong())
                while (true) { if (x.dayOfWeek.value in days) return x.toEpochDay(); x = x.plusDays(1) }
                @Suppress("UNREACHABLE_CODE") null
            }
            "md" -> {
                val n = p.getOrNull(1)?.toIntOrNull() ?: return null
                var m = YearMonth.from(d)
                repeat(14) {
                    val x = dateIn(m, n)
                    if (x.toEpochDay() > from) return x.toEpochDay()
                    m = m.plusMonths(1)
                }
                null
            }
            "mn" -> {
                val nth = p.getOrNull(1)?.toIntOrNull() ?: return null
                val dow = DayOfWeek.of((p.getOrNull(2)?.toIntOrNull() ?: return null).coerceIn(1, 7))
                var m = YearMonth.from(d)
                repeat(14) {
                    val x = nthIn(m, nth, dow)
                    if (x != null && x.toEpochDay() > from) return x.toEpochDay()
                    m = m.plusMonths(1)
                }
                null
            }
            "mw" -> {
                val first = (p.getOrNull(1)?.toIntOrNull() ?: 1) > 0
                var m = YearMonth.from(d)
                repeat(14) {
                    val x = workdayIn(m, first, ::workday)
                    if (x.toEpochDay() > from) return x.toEpochDay()
                    m = m.plusMonths(1)
                }
                null
            }
            else -> null
        }
    }

    /** The first day the rule falls on, from [day] on (the day itself if it fits): where a new repeating task starts. */
    fun firstFrom(code: String, day: Long, works: (Long) -> Boolean): Long = when (code.substringBefore(':')) {
        "wk", "md", "mn", "mw", "wd" -> next(code, day - 1, works) ?: day
        else -> day
    }

    /** The days the task falls on between [from] and [to] (inclusive), starting at its own [day]: the calendar's future copies. */
    fun days(code: String, day: Long, from: Long, to: Long, works: (Long) -> Boolean, limit: Int = 400): List<Long> {
        if (code.isEmpty() || day <= 0) return emptyList()
        val out = ArrayList<Long>()
        var x = day; var n = 0
        while (x <= to && n++ < limit) {
            if (x >= from) out += x
            x = next(code, x, works) ?: break
        }
        return out
    }

    private fun dateIn(m: YearMonth, n: Int): LocalDate = if (n < 0) m.atEndOfMonth().plusDays((n + 1).toLong()) else m.atDay(n.coerceIn(1, m.lengthOfMonth()))

    private fun nthIn(m: YearMonth, nth: Int, dow: DayOfWeek): LocalDate? {
        if (nth < 0) return m.atEndOfMonth().with(TemporalAdjusters.lastInMonth(dow))
        val x = m.atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(nth, dow))
        return x.takeIf { YearMonth.from(it) == m }
    }

    private fun workdayIn(m: YearMonth, first: Boolean, workday: (LocalDate) -> Boolean): LocalDate {
        var x = if (first) m.atDay(1) else m.atEndOfMonth()
        // a month with no working day at all (a long holiday) – its first or last day
        repeat(m.lengthOfMonth()) { if (workday(x)) return x; x = if (first) x.plusDays(1) else x.minusDays(1) }
        return if (first) m.atDay(1) else m.atEndOfMonth()
    }

    private val dayRu = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    private val dayEn = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val dayRuAcc = listOf("понедельник", "вторник", "среду", "четверг", "пятницу", "субботу", "воскресенье")
    private val dayEnFull = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    private fun ordRu(n: Int, dow: Int) = when (n) {
        -1 -> if (dow in listOf(3, 5, 6)) "последнюю" else if (dow == 7) "последнее" else "последний"
        1 -> if (dow in listOf(3, 5, 6)) "первую" else if (dow == 7) "первое" else "первый"
        2 -> if (dow in listOf(3, 5, 6)) "вторую" else if (dow == 7) "второе" else "второй"
        3 -> if (dow in listOf(3, 5, 6)) "третью" else if (dow == 7) "третье" else "третий"
        else -> if (dow in listOf(3, 5, 6)) "четвёртую" else if (dow == 7) "четвёртое" else "четвёртый"
    }
    private fun ordEn(n: Int) = when (n) { -1 -> "last"; 1 -> "first"; 2 -> "second"; 3 -> "third"; else -> "fourth" }

    /** The rule in plain words: «каждые 3 дня», «по пн, ср, пт», «15-го числа», «во вторую среду месяца». */
    fun name(code: String): String {
        val p = code.split(':')
        return when (p[0]) {
            "" -> tr("не повторять", "once")
            "d" -> tr("каждый день", "daily"); "wd" -> tr("по рабочим дням", "on working days"); "w" -> tr("каждую неделю", "weekly")
            "2w" -> tr("раз в 2 недели", "every 2 weeks"); "m" -> tr("каждый месяц", "monthly"); "y" -> tr("каждый год", "yearly")
            "n" -> {
                val n = p.getOrNull(1)?.toIntOrNull() ?: 1
                if (n == 1) return name(when (p.getOrNull(2)) { "d" -> "d"; "w" -> "w"; "m" -> "m"; else -> "y" })
                when (p.getOrNull(2)) {
                    "d" -> tr("каждые ${plural(n, "день", "дня", "дней")}", "every $n days")
                    "w" -> tr("каждые ${plural(n, "неделю", "недели", "недель")}", "every $n weeks")
                    "m" -> tr("каждые ${plural(n, "месяц", "месяца", "месяцев")}", "every $n months")
                    else -> tr("каждые ${plural(n, "год", "года", "лет")}", "every $n years")
                }
            }
            "wk" -> {
                val every = if (p.size >= 3) p[1].toIntOrNull() ?: 1 else 1
                val days = (if (p.size >= 3) p[2] else p.getOrNull(1).orEmpty()).split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.sorted()
                val list = tr(days.joinToString(", ") { dayRu[it - 1] }, days.joinToString(", ") { dayEn[it - 1] })
                if (every > 1) tr("по $list раз в ${plural(every, "неделю", "недели", "недель")}", "$list every $every weeks") else tr("по $list", "on $list")
            }
            "md" -> (p.getOrNull(1)?.toIntOrNull() ?: 1).let { n -> if (n < 0) tr("в последний день месяца", "on the last day of the month") else tr("$n-го числа каждого месяца", "on the ${n}th of each month") }
            "mn" -> {
                val n = p.getOrNull(1)?.toIntOrNull() ?: 1; val w = (p.getOrNull(2)?.toIntOrNull() ?: 1).coerceIn(1, 7)
                val o = ordRu(n, w)
                tr("${if (o.startsWith("втор")) "во" else "в"} $o ${dayRuAcc[w - 1]} месяца", "on the ${ordEn(n)} ${dayEnFull[w - 1]} of the month")
            }
            "mw" -> if ((p.getOrNull(1)?.toIntOrNull() ?: 1) > 0) tr("в первый рабочий день месяца", "on the first working day of the month")
                else tr("в последний рабочий день месяца", "on the last working day of the month")
            else -> tr("не повторять", "once")
        }
    }

    private fun plural(n: Int, one: String, few: String, many: String): String {
        val m10 = n % 10; val m100 = n % 100
        val w = if (m10 == 1 && m100 != 11) one else if (m10 in 2..4 && m100 !in 12..14) few else many
        return if (n == 1) w else "$n $w"
    }
}
