package app.deskling.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * What the Secretary understood from one line: «позвонить заказчику в пятницу в 15:00 #Ремонт @звонки +клиенты ~30м».
 * The words she understood are taken out of [title]; [heard] lists them for the little tags under the field.
 */
data class Draft(
    val title: String,
    val day: Long = 0,
    val time: Int = -1,
    val deadline: Long = 0,
    val shelf: Long = 0,
    val someday: Boolean = false,
    val urgent: Boolean = false,
    val important: Boolean = false,
    val context: String = "",
    val estimate: Int = 0,
    val folder: String = "",
    val waitFor: String = "",
    val trip: Boolean = false,
    val until: Long = 0,
    val repeat: String = "",
    val remind: Boolean = false,
    val tags: List<String> = emptyList(),
    val heard: List<String> = emptyList(),
)

/**
 * Reads dates, times and marks out of a line in Russian or English. No \b or \w: Android's regex engine and the JVM's
 * (in the unit tests) disagree on them for Cyrillic, so word edges are spelled out with \p{L}.
 */
object Parse {
    private const val A = "(?<![\\p{L}\\d])"   // a word starts here
    private const val Z = "(?![\\p{L}\\d])"    // a word ends here
    private val SPACES = Regex("\\s+")
    private val TAIL = Regex("(?i)(?:^|\\s)(в|во|на|к|ко|до|с|by|at|on|in|to)\\s*[,.]?$")
    /** Compiled once (#24): the line is read again at every letter typed, and building some sixty patterns each time made the typing lag. */
    private val compiled = java.util.concurrent.ConcurrentHashMap<String, Regex>()
    private fun rx(s: String) = compiled.getOrPut(s) { Regex(s, setOf(RegexOption.IGNORE_CASE)) }

    private val WEEKDAYS_RU = listOf("понедельник", "вторник", "сред", "четверг", "пятниц", "суббот", "воскресен")
    private val WEEKDAYS_EN = listOf("monday|mon", "tuesday|tue|tues", "wednesday|wed", "thursday|thu|thurs", "friday|fri", "saturday|sat", "sunday|sun")
    private val SHORT_RU = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    private val MONTHS_RU = listOf("январ", "феврал", "март", "апрел", "ма[йяе]", "июн", "июл", "август", "сентябр", "октябр", "ноябр", "декабр")
    private val MONTHS_EN = listOf("january|jan", "february|feb", "march|mar", "april|apr", "may", "june|jun", "july|jul", "august|aug", "september|sept|sep", "october|oct", "november|nov", "december|dec")

    /** «в среду», «каждую пятницу»: the accusative only, so «в среде разработки» stays a phrase. */
    private val WD_RU = "(понедельник|вторник|среду|четверг|пятницу|субботу|воскресенье|" + SHORT_RU.joinToString("|") + ")$Z"
    /** «к среде», «до пятницы»: any case. */
    private val WD_RU_ANY = "(понедельник[ауе]?|вторник[ауе]?|сред[уые]|четверг[ауе]?|пятниц[уые]|суббот[уые]|воскресень[еяю]|" + SHORT_RU.joinToString("|") + ")$Z"
    private val WD_EN = "(" + WEEKDAYS_EN.joinToString("|") + ")$Z"
    private val MON_RU = "(" + MONTHS_RU.joinToString("|") { if (it.startsWith("ма[")) it else "$it\\p{L}*" } + ")$Z"
    private val MON_EN = "(" + MONTHS_EN.joinToString("|") + ")$Z"
    private val WD = "(?:$WD_RU|$WD_EN)"
    private val WD_ANY = "(?:$WD_RU_ANY|$WD_EN)"
    private val MON = "(?:$MON_RU|$MON_EN)"

    private fun weekdayOf(w: String): Int? {
        val s = w.lowercase()
        WEEKDAYS_RU.forEachIndexed { i, p -> if (s.startsWith(p)) return i + 1 }
        SHORT_RU.forEachIndexed { i, p -> if (s == p) return i + 1 }
        WEEKDAYS_EN.forEachIndexed { i, p -> if (p.split('|').any { s == it }) return i + 1 }
        return null
    }
    private fun monthOf(w: String): Int? {
        val s = w.lowercase()
        MONTHS_RU.forEachIndexed { i, p -> if (rx("^$p").containsMatchIn(s)) return i + 1 }
        MONTHS_EN.forEachIndexed { i, p -> if (p.split('|').any { s == it }) return i + 1 }
        return null
    }
    private val NUM = mapOf("один" to 1, "одну" to 1, "одна" to 1, "два" to 2, "две" to 2, "три" to 3, "четыре" to 4, "пять" to 5, "шесть" to 6, "семь" to 7,
        "десять" to 10, "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "ten" to 10)
    private fun num(s: String?): Int? = s?.lowercase()?.let { it.toIntOrNull() ?: NUM[it] }

    /** The next such weekday after [from] (a week later if it is today). [next] skips to next week's one. */
    fun nextWeekday(from: Long, iso: Int, next: Boolean = false): Long {
        val d = LocalDate.ofEpochDay(from)
        var r = d.with(TemporalAdjusters.next(DayOfWeek.of(iso))).toEpochDay()
        if (next && r - weekStart(from) < 7) r += 7
        return r
    }
    /** A day and month this year, or next year if it has passed. */
    fun dateOf(today: Long, dayOfMonth: Int, month: Int, year: Int? = null): Long? {
        val t = LocalDate.ofEpochDay(today)
        val y = year?.let { if (it < 100) 2000 + it else it } ?: t.year
        val d = runCatching { LocalDate.of(y, month, dayOfMonth) }.getOrNull() ?: return null
        return if (year == null && d.isBefore(t)) runCatching { LocalDate.of(y + 1, month, dayOfMonth).toEpochDay() }.getOrNull() else d.toEpochDay()
    }
    /** The 15th: this month's, or next month's if it has passed. */
    fun dayOfMonth(today: Long, n: Int): Long? {
        val t = LocalDate.ofEpochDay(today)
        if (n !in 1..31) return null
        var m = t.withDayOfMonth(1)
        repeat(3) {
            if (n <= m.lengthOfMonth()) { val d = m.withDayOfMonth(n); if (!d.isBefore(t)) return d.toEpochDay() }
            m = m.plusMonths(1)
        }
        return null
    }
    /** The first day of the month next to come with that number (this month's counts only if it is today). */
    fun monthStart(today: Long, month: Int): Long {
        val t = LocalDate.ofEpochDay(today)
        var d = LocalDate.of(t.year, month, 1)
        if (d.isBefore(t)) d = d.plusYears(1)
        return d.toEpochDay()
    }
    private fun endOfMonth(today: Long) = LocalDate.ofEpochDay(today).with(TemporalAdjusters.lastDayOfMonth()).toEpochDay()
    private fun friday(today: Long) = weekStart(today) + 4

    private class State(var text: String, val today: Long, val now: Int) {
        var d = Draft("")
        val heard = ArrayList<String>()
    }

    /** The title names a trip itself: it begins with the word (#38). */
    fun isTrip(title: String) = rx("^\\s*(?:в\\s+|on\\s+a\\s+|a\\s+)?(командировк\\p{L}*|business trip|trip)$Z").containsMatchIn(title)

    fun read(line: String, today: Long, nowMin: Int = 12 * 60): Draft {
        val st = State(" $line ", today, nowMin)
        fun once(r: Regex, f: (MatchResult) -> Boolean) {
            val m = r.find(st.text) ?: return
            if (!f(m)) return
            st.heard += m.value.trim()
            st.text = st.text.substring(0, m.range.first) + " " + st.text.substring(m.range.last + 1)
        }
        val t = today

        // tags first: #folder @context +tag (a word after the plus, so «+7 999…» stays a phone number)
        once(rx("(?<=\\s)#([\\p{L}\\d_-]+)")) { st.d = st.d.copy(folder = it.groupValues[1].replace('_', ' ')); true }
        repeat(5) { once(rx("(?<=\\s)\\+(\\p{L}[\\p{L}\\d_-]*)")) { st.d = st.d.copy(tags = st.d.tags + it.groupValues[1].replace('_', ' ')); true } }
        once(rx("(?<=\\s)@([\\p{L}\\d_-]+)")) { st.d = st.d.copy(context = contextOf(it.groupValues[1])); true }
        // ~30м, ≈1,5ч
        once(rx("[~≈]\\s*(\\d+(?:[.,]\\d+)?)\\s*(ч|час\\p{L}*|h|hours?|м|мин\\p{L}*|m|min\\p{L}*)$Z")) {
            val v = it.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@once false
            val u = it.groupValues[2].lowercase()
            val m = if (u.startsWith("ч") || u.startsWith("h")) (v * 60).toInt() else v.toInt()
            st.d = st.d.copy(estimate = m.coerceIn(5, 16 * 60)); true
        }
        // priority marks
        once(rx("(?<=\\s)!!(?=\\s)")) { st.d = st.d.copy(urgent = true, important = true); true }
        once(rx("(?<=\\s)!(?=\\s)")) { st.d = st.d.copy(important = true); true }
        once(rx("${A}(срочно|urgent|asap)$Z")) { st.d = st.d.copy(urgent = true); true }
        once(rx("${A}(важно|important)$Z")) { st.d = st.d.copy(important = true); true }
        once(rx("${A}(когда[- ]нибудь|some ?day|maybe later)$Z")) { st.d = st.d.copy(someday = true); true }
        once(rx("${A}(напомни(?:ть)?(?: мне)?|remind me(?: to)?)$Z")) { st.d = st.d.copy(remind = true); true }

        // repeats
        once(rx("${A}(каждый день|ежедневно|every day|daily)$Z")) { st.d = st.d.copy(repeat = "d", day = t); true }
        once(rx("${A}(по будням|каждый будний день|every weekday|weekdays)$Z")) { st.d = st.d.copy(repeat = "wd", day = nextWorkday(t - 1)); true }
        once(rx("${A}(?:кажд\\p{L}*|every)\\s+$WD")) {
            val w = weekdayOf(it.groupValues[1].ifEmpty { it.groupValues[2] }) ?: return@once false
            val wd = LocalDate.ofEpochDay(t).dayOfWeek.value
            st.d = st.d.copy(repeat = "w", day = if (wd == w) t else nextWeekday(t, w)); true
        }
        once(rx("${A}(раз в (?:2|две) недели|каждые (?:2|две) недели|every (?:2|two) weeks|biweekly|fortnightly)$Z")) { st.d = st.d.copy(repeat = "2w", day = if (st.d.day == 0L) t else st.d.day); true }
        once(rx("${A}(каждую неделю|еженедельно|every week|weekly)$Z")) { st.d = st.d.copy(repeat = "w", day = if (st.d.day == 0L) t else st.d.day); true }
        once(rx("${A}(каждый месяц|ежемесячно|every month|monthly)$Z")) { st.d = st.d.copy(repeat = "m"); true }
        once(rx("${A}(каждый год|ежегодно|every year|yearly)$Z")) { st.d = st.d.copy(repeat = "y"); true }

        // waiting for someone
        once(rx("${A}(?:жду|ждать|ждём)(?:\\s+ответа)?\\s+от\\s+(\\p{L}+)(\\s+\\p{Lu}\\p{L}*)?")) { st.d = st.d.copy(waitFor = (it.groupValues[1] + it.groupValues[2]).trim()); true }
        once(rx("${A}(?:waiting for|wait for|waiting on)\\s+(\\p{L}+)(\\s+\\p{Lu}\\p{L}*)?")) { st.d = st.d.copy(waitFor = (it.groupValues[1] + it.groupValues[2]).trim()); true }

        // a business trip: the word stays in the title. Only when the task *is* the trip – it opens the title
        // («Командировка в Казань», «В командировку», «Business trip to Leeds»); «Оформить командировку Ивану» is an ordinary task (#38)
        if (isTrip(st.text)) st.d = st.d.copy(trip = true)
        // ranges: 3–5 марта, с 3 по 5 марта, March 3-5
        once(rx("${A}(?:с\\s+)?(\\d{1,2})\\s*(?:[-–—]|по)\\s*(\\d{1,2})\\s+$MON")) {
            val m = monthOf(it.groupValues[3].ifEmpty { it.groupValues[4] }) ?: return@once false
            val a = dateOf(t, it.groupValues[1].toInt(), m) ?: return@once false
            val b = dateOf(t, it.groupValues[2].toInt(), m) ?: return@once false
            st.d = st.d.copy(day = a, until = if (b >= a) b else a, trip = true); true
        }
        once(rx("${A}$MON_EN\\s+(\\d{1,2})\\s*[-–—]\\s*(\\d{1,2})$Z")) {
            val m = monthOf(it.groupValues[1]) ?: return@once false
            val a = dateOf(t, it.groupValues[2].toInt(), m) ?: return@once false
            val b = dateOf(t, it.groupValues[3].toInt(), m) ?: return@once false
            st.d = st.d.copy(day = a, until = if (b >= a) b else a, trip = true); true
        }

        // deadlines: к пятнице, до 15 марта, к 15-му, к концу месяца, by Friday
        val by = "(?:к|ко|до|by|before)\\s+"
        once(rx("$A(?:к концу месяца|до конца месяца|by the end of the month|by end of month)$Z")) { st.d = st.d.copy(deadline = endOfMonth(t)); true }
        once(rx("$A(?:к концу недели|до конца недели|by the end of the week|by end of week)$Z")) { st.d = st.d.copy(deadline = maxOf(t, friday(t))); true }
        once(rx("$A$by(\\d{1,2})\\s+$MON(?:\\s+(\\d{4}))?")) {
            val m = monthOf(it.groupValues[2].ifEmpty { it.groupValues[3] }) ?: return@once false
            val d = dateOf(t, it.groupValues[1].toInt(), m, it.groupValues[4].toIntOrNull()) ?: return@once false
            st.d = st.d.copy(deadline = d); true
        }
        once(rx("$A$by$MON_EN\\s+(\\d{1,2})(?:st|nd|rd|th)?$Z")) {
            val m = monthOf(it.groupValues[1]) ?: return@once false
            st.d = st.d.copy(deadline = dateOf(t, it.groupValues[2].toInt(), m) ?: return@once false); true
        }
        once(rx("$A$by(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?$Z")) {
            val d = dateOf(t, it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toIntOrNull()) ?: return@once false
            st.d = st.d.copy(deadline = d); true
        }
        once(rx("$A$by(?:the\\s+)?(\\d{1,2})(?:-?(?:го|му|е|th|st|nd|rd))?(?:\\s+(?:числ\\p{L}*))?$Z")) {
            st.d = st.d.copy(deadline = dayOfMonth(t, it.groupValues[1].toInt()) ?: return@once false); true
        }
        once(rx("$A$by(?:the\\s+)?$WD_ANY")) {
            val w = weekdayOf(it.groupValues[1].ifEmpty { it.groupValues[2] }) ?: return@once false
            st.d = st.d.copy(deadline = if (LocalDate.ofEpochDay(t).dayOfWeek.value == w) t else nextWeekday(t, w)); true
        }

        // put aside till a month: отложить до марта, напомнить в марте, в марте, in March, until March
        once(rx("$A(?:отложить\\s+|отложи\\s+)?(?:до|until|till)\\s+$MON")) {
            val m = monthOf(it.groupValues[1].ifEmpty { it.groupValues[2] }) ?: return@once false
            st.d = st.d.copy(shelf = monthStart(t + 1, m)); true
        }
        once(rx("$A(?:в|in)\\s+$MON(?!\\s+\\d)")) {
            val m = monthOf(it.groupValues[1].ifEmpty { it.groupValues[2] }) ?: return@once false
            st.d = st.d.copy(shelf = monthStart(t + 1, m)); true
        }
        once(rx("$A(?:в следующем месяце|next month)$Z")) { st.d = st.d.copy(shelf = LocalDate.ofEpochDay(t).plusMonths(1).withDayOfMonth(1).toEpochDay()); true }

        // days
        once(rx("${A}(послезавтра|day after tomorrow)$Z")) { st.d = st.d.copy(day = t + 2); true }
        once(rx("${A}(сегодня|today|tonight)$Z")) { st.d = st.d.copy(day = t); if (it.value.trim().lowercase() == "tonight" && st.d.time < 0) st.d = st.d.copy(time = 19 * 60); true }
        once(rx("${A}(завтра|tomorrow)$Z")) { st.d = st.d.copy(day = t + 1); true }
        once(rx("${A}(?:на следующей неделе|next week)$Z")) { st.d = st.d.copy(day = weekStart(t) + 7); true }
        once(rx("${A}(?:в выходные|на выходных|this weekend|on the weekend|at the weekend)$Z")) {
            val wd = LocalDate.ofEpochDay(t).dayOfWeek.value
            st.d = st.d.copy(day = if (wd >= 6) t else weekStart(t) + 5); true
        }
        once(rx("${A}(?:в конце месяца|at the end of the month)$Z")) { st.d = st.d.copy(day = endOfMonth(t)); true }
        once(rx("${A}(?:через|in)\\s+(\\d+|\\p{L}+)?\\s*(д(?:ень|ня|ней)|days?|недел\\p{L}*|weeks?|месяц\\p{L}*|months?)$Z")) {
            val n = if (it.groupValues[1].isEmpty()) 1 else num(it.groupValues[1]) ?: return@once false
            val u = it.groupValues[2].lowercase()
            val d = when {
                u.startsWith("д") || u.startsWith("day") -> t + n
                u.startsWith("недел") || u.startsWith("week") -> t + 7L * n
                else -> LocalDate.ofEpochDay(t).plusMonths(n.toLong()).toEpochDay()
            }
            st.d = st.d.copy(day = d); true
        }
        // «в среду» is a weekday only with the preposition («настроить среду» is not); English may drop the «on»
        once(rx("$A(?:в|во)\\s+(?:(следующ\\p{L}*)\\s+)?$WD_RU")) {
            val w = weekdayOf(it.groupValues[2]) ?: return@once false
            st.d = st.d.copy(day = nextWeekday(t, w, it.groupValues[1].isNotEmpty())); true
        }
        once(rx("$A(?:on\\s+)?(?:(next)\\s+)?$WD_EN")) {
            val w = weekdayOf(it.groupValues[2]) ?: return@once false
            // «sun», «wed» alone are words; only a full name stands without «on»
            if (!it.value.trim().startsWith("on", true) && it.groupValues[1].isEmpty() && it.groupValues[2].length <= 4) return@once false
            st.d = st.d.copy(day = nextWeekday(t, w, it.groupValues[1].isNotEmpty())); true
        }
        once(rx("$A(\\d{1,2})\\s+$MON(?:\\s+(\\d{4}))?")) {
            val m = monthOf(it.groupValues[2].ifEmpty { it.groupValues[3] }) ?: return@once false
            st.d = st.d.copy(day = dateOf(t, it.groupValues[1].toInt(), m, it.groupValues[4].toIntOrNull()) ?: return@once false); true
        }
        once(rx("$A(?:on\\s+)?$MON_EN\\s+(\\d{1,2})(?:st|nd|rd|th)?$Z")) {
            val m = monthOf(it.groupValues[1]) ?: return@once false
            st.d = st.d.copy(day = dateOf(t, it.groupValues[2].toInt(), m) ?: return@once false); true
        }
        once(rx("$A(\\d{1,2})\\.(\\d{1,2})(?:\\.(\\d{2,4}))?$Z")) {
            st.d = st.d.copy(day = dateOf(t, it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toIntOrNull()) ?: return@once false); true
        }
        once(rx("$A(\\d{1,2})/(\\d{1,2})$Z")) {
            st.d = st.d.copy(day = dateOf(t, it.groupValues[2].toInt(), it.groupValues[1].toInt()) ?: return@once false); true
        }
        once(rx("$A(?:on the\\s+)?(\\d{1,2})(?:-?(?:го|th|st|nd|rd))(?:\\s+числ\\p{L}*)?$Z")) {
            st.d = st.d.copy(day = dayOfMonth(t, it.groupValues[1].toInt()) ?: return@once false); true
        }
        once(rx("$A(\\d{1,2})\\s+числ\\p{L}*$Z")) {
            st.d = st.d.copy(day = dayOfMonth(t, it.groupValues[1].toInt()) ?: return@once false); true
        }

        // times
        once(rx("$A(?:в|во|at|@)?\\s*(\\d{1,2})[:.](\\d{2})\\s*(am|pm)?$Z")) {
            var h = it.groupValues[1].toInt(); val m = it.groupValues[2].toInt()
            if (h > 23 || m > 59) return@once false
            if (it.groupValues[3].equals("pm", true) && h < 12) h += 12
            if (it.groupValues[3].equals("am", true) && h == 12) h = 0
            st.d = st.d.copy(time = h * 60 + m); true
        }
        once(rx("$A(?:в|at)\\s+(\\d{1,2})\\s*(утра|дня|вечера|ночи|час\\p{L}*(?:\\s+(?:утра|дня|вечера|ночи))?|am|pm)$Z")) {
            var h = it.groupValues[1].toInt(); val w = it.groupValues[2].lowercase()
            if (h > 23) return@once false
            if ((w.endsWith("дня") || w.endsWith("вечера") || w == "pm") && h < 12) h += 12
            if (w == "am" && h == 12) h = 0
            if (w.startsWith("час") && !w.contains("утра") && !w.contains("ночи") && h in 1..7) h += 12
            st.d = st.d.copy(time = h * 60); true
        }
        once(rx("$A(?:в|at)\\s+(\\d{1,2})(?=\\s*(?:$|[,.;!?]))")) {
            var h = it.groupValues[1].toInt()
            if (h > 23) return@once false
            if (h in 1..7) h += 12
            st.d = st.d.copy(time = h * 60); true
        }
        once(rx("${A}(утром|с утра|in the morning)$Z")) { if (st.d.time >= 0) return@once false; st.d = st.d.copy(time = 9 * 60); true }
        once(rx("${A}(в обед|днём|днем|at noon|at lunch)$Z")) { if (st.d.time >= 0) return@once false; st.d = st.d.copy(time = 13 * 60); true }
        once(rx("${A}(вечером|in the evening)$Z")) { if (st.d.time >= 0) return@once false; st.d = st.d.copy(time = 19 * 60); true }

        var d = st.d
        // a time with no day: today if it is still ahead, else tomorrow
        if (d.time >= 0 && d.day == 0L && d.shelf == 0L) d = d.copy(day = if (d.time > nowMin) t else t + 1)
        // a deadline in two days or less is urgent by itself
        if (d.deadline > 0 && d.deadline - t <= 2) d = d.copy(urgent = true)
        var title = st.text.replace(SPACES, " ").trim()
        // prepositions left hanging at the end, stray punctuation
        repeat(3) { title = title.replace(TAIL, "").trim().trim(',', ';', '-', '–').trim() }
        if (d.context.isEmpty()) d = d.copy(context = guessContext(title))
        return d.copy(title = title.cap(), heard = st.heard.filter { it.isNotBlank() })
    }

    fun contextOf(w: String): String = when (val s = w.lowercase()) {
        "звонки", "звонок", "позвонить", "телефон", "calls", "call", "phone" -> "calls"
        "компьютер", "комп", "пк", "почта", "computer", "pc", "email", "mail" -> "computer"
        "город", "в_городе", "поручения", "дела", "errands", "town", "out" -> "errands"
        "офис", "работа", "office", "work" -> "office"
        else -> s
    }

    private val CALL = rx("^(позвонить|созвониться|перезвонить|набрать|обзвонить|call|phone|ring)$Z")
    private val MAIL = rx("^(написать письмо|ответить на письмо|отправить письмо|написать на почту|email|e-mail|reply to)$Z")
    private val OUT = rx("^(купить|забрать|отнести|отвезти|сдать|получить посылку|заехать|buy|pick up|drop off)$Z")
    fun guessContext(title: String): String = when {
        CALL.containsMatchIn(title) -> "calls"
        MAIL.containsMatchIn(title) -> "computer"
        OUT.containsMatchIn(title) -> "errands"
        else -> ""
    }

    fun nextWorkday(after: Long): Long { var d = after + 1; while (LocalDate.ofEpochDay(d).dayOfWeek.value >= 6) d++; return d }
}
