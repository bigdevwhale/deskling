package app.deskling.domain

import app.deskling.data.Task
import java.time.LocalDate

/** A small task of the day or the week: done by itself when the work shows it; claimed for paperclips by a tap. */
class Quest(val id: String, val weekly: Boolean, val ru: String, val en: String, val reward: Int, val fits: (Book) -> Boolean = { true },
            val goal: Int = 0, val count: ((Book, List<Task>) -> Int)? = null, // a countable quest shows «1 of 3» (#45)
            val done: (Book, List<Task>) -> Boolean = { b, l -> count != null && count(b, l) >= goal }) {
    val title get() = Say.g(tr(ru, en))
}

object Quests {
    const val CHEST_DAY = 10
    const val CHEST_WEEK = 30

    private val daily = listOf(
        Quest("done3", false, "Сделай три дела", "Get three things done", 5, goal = 3, count = { _, l -> l.size }),
        Quest("done5", false, "Сделай пять дел", "Get five things done", 8, goal = 5, count = { _, l -> l.size }),
        Quest("frog", false, "Сделай трудное дело дня", "Do the hardest task of the day", 8) { b, _ -> b.frogsIn(b.today, b.today) > 0 },
        Quest("brief", false, "Проведи утреннюю летучку", "Hold the morning briefing", 5, fits = { it.workday(it.today) }) { b, _ -> b.today in b.s.briefs },
        Quest("inbox0", false, "Разбери входящие до нуля", "Get the inbox to zero", 6) { b, _ -> b.inbox.isEmpty() && (b.today in b.s.briefs || b.tasks.any { dayOf(it.created) == b.today }) },
        Quest("hot", false, "Закрой дело из лотка «Горит»", "Close a task from the «On fire» tray", 6, fits = { b -> b.tray(Tray.HOT).isNotEmpty() || b.doneToday.any { b.hot(it) } }) { b, l -> l.any { b.hot(it) } },
        Quest("estimate", false, "Оцени время двух новых дел", "Estimate the time of two new tasks", 4, goal = 2, count = { b, _ -> b.tasks.count { dayOf(it.created) == b.today && it.estimate > 0 } }),
        Quest("call", false, "Сделай звонок из списка «звонки»", "Make a call from the «calls» list", 5, fits = { b -> b.open.any { "calls" in it.contexts } }) { _, l -> l.any { "calls" in it.contexts } },
        Quest("old", false, "Закрой дело, которое ждёт больше недели", "Close a task that's waited over a week", 6, fits = { b -> b.open.any { b.today - dayOf(it.created) >= 7 } }) { b, l -> l.any { b.today - dayOf(it.created) >= 7 } },
        Quest("ontime", false, "Закончи работу вовремя", "Stop work on time", 6, fits = { it.workday(it.today) }) { b, _ -> b.today in b.onTime },
        Quest("plan", false, "Запланируй что-нибудь на завтра", "Plan something for tomorrow", 4) { b, _ -> b.open.any { it.day == b.today + 1 } },
    )
    private val weekly = listOf(
        Quest("review", true, "Проведи пятничную планёрку", "Hold the Friday review", 20) { b, _ -> b.week in b.s.reviews },
        Quest("done15", true, "Пятнадцать дел за неделю", "Fifteen tasks this week", 20, goal = 15, count = { _, l -> l.size }),
        Quest("honest3", true, "Три честных дня", "Three honest days", 20, goal = 3, count = { b, _ -> b.honest.count { it >= b.week } }),
        Quest("frogs3", true, "Три трудных дела за неделю", "Three hardest tasks this week", 15, goal = 3, count = { b, _ -> b.frogsIn(b.week, b.today) }),
        Quest("archive", true, "Сделай отложенное дело", "Do something that was put off", 15, fits = { b -> b.tasks.any { it.shelf > 0 || it.someday } }) { _, l -> l.any { it.shelf > 0 || it.someday } },
        Quest("clean", true, "Ни одного просроченного дела к пятнице", "No overdue tasks by Friday", 20) { b, _ -> b.overdueList.isEmpty() && LocalDate.ofEpochDay(b.today).dayOfWeek.value >= 5 },
        Quest("folders3", true, "Дела в трёх разных папках", "Tasks in three different folders", 15, fits = { it.folders.count { f -> f.closed == 0L } >= 3 },
            goal = 3, count = { _, l -> l.map { it.folderId }.filter { it > 0 }.distinct().size }),
        Quest("courier", true, "Закрой поручение у Курьера", "Close one of the Courier's errands", 15, fits = { it.waiting.isNotEmpty() }) { _, l -> l.any { it.waitFor.isNotBlank() } },
    )
    val every: List<Quest> = daily + weekly
    val byId: Map<String, Quest> = every.associateBy { it.id }

    private fun pick(pool: List<Quest>, b: Book, seed: Int, n: Int): List<Quest> {
        val fit = pool.filter { it.fits(b) }
        val r = Rand(seed); return fit.sortedBy { r.next() }.take(n)
    }
    fun today(b: Book) = pick(daily, b, b.today.toInt() * 31 + 7, 3)
    fun week(b: Book) = pick(weekly, b, b.week.toInt() * 17 + 3, 3)

    fun key(q: Quest, b: Book) = if (q.weekly) "w:${b.week}:${q.id}" else "d:${b.today}:${q.id}"
    fun chestKey(weekly: Boolean, b: Book) = if (weekly) "w:${b.week}:chest" else "d:${b.today}:chest"
    private fun list(q: Quest, b: Book) = if (q.weekly) b.done.filter { it.doneDay >= b.week } else b.doneToday
    fun isDone(q: Quest, b: Book) = q.done(b, list(q, b))
    /** How far a countable quest has got, capped at its goal; null for a yes-or-no one. */
    fun progress(q: Quest, b: Book): Int? = q.count?.invoke(b, list(q, b))?.coerceAtMost(q.goal)
    fun claimed(q: Quest, b: Book) = key(q, b) in b.s.claimed
    /** Quests done and not yet claimed, for the red dot. */
    fun waiting(b: Book) = (today(b) + week(b)).count { isDone(it, b) && !claimed(it, b) } +
        listOf(false, true).count { w -> val l = if (w) week(b) else today(b); l.isNotEmpty() && l.all { claimed(it, b) } && chestKey(w, b) !in b.s.claimed }
}

/**
 * Rubber stamps in the stamp book: ladders of the same thing at growing heights.
 * [pic] is the picture (stamp_0..15); a stamp id is "<ladder>:<goal>".
 */
class Ladder(val id: String, val pic: Int, val ru: String, val en: String, val goals: List<Int>, val unitRu: Triple<String, String, String>, val unitEn: Pair<String, String>,
             val value: (Book) -> Int) {
    val title get() = tr(ru, en)
    fun what(goal: Int) = count(goal, unitRu.first, unitRu.second, unitRu.third, unitEn.first, unitEn.second)
}

data class Stamp(val ladder: Ladder, val tier: Int, val goal: Int) {
    val id get() = "${ladder.id}:$goal"
    val title get() = ladder.title + " " + roman(tier + 1)
}

private fun roman(n: Int) = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X").getOrElse(n - 1) { "$n" }

object Stamps {
    private val TASKS = Triple("дело", "дела", "дел") to ("task" to "tasks")
    private val DAYS = Triple("день", "дня", "дней") to ("day" to "days")
    val ladders = listOf(
        Ladder("done", 0, "Исполнено", "Done", listOf(1, 10, 50, 100, 250, 500, 1000, 2500), TASKS.first, TASKS.second) { it.done.size },
        Ladder("frogs", 1, "Трудное первым", "Hardest first", listOf(1, 5, 15, 30, 60, 100), Triple("трудное дело", "трудных дела", "трудных дел"), "hardest task" to "hardest tasks") { it.frogs },
        Ladder("honest", 2, "Честный план", "Honest plan", listOf(1, 5, 15, 30, 60, 100), Triple("честный день", "честных дня", "честных дней"), "honest day" to "honest days") { it.honest.size },
        Ladder("estimate", 3, "Хронометраж", "Timekeeping", listOf(1, 10, 50, 150, 400), Triple("дело с оценкой", "дела с оценкой", "дел с оценкой"), "estimated task" to "estimated tasks") { it.estimated },
        Ladder("courier", 4, "Поручения", "Errands", listOf(1, 5, 15, 40, 100), Triple("поручение", "поручения", "поручений"), "errand" to "errands") { it.delegatedDone },
        Ladder("trips", 5, "Командировки", "Business trips", listOf(1, 3, 10, 25), Triple("поездка", "поездки", "поездок"), "trip" to "trips") { it.tripsDone },
        Ladder("calls", 6, "На проводе", "On the line", listOf(1, 10, 50, 150), Triple("звонок", "звонка", "звонков"), "call" to "calls") { it.calls },
        Ladder("early", 7, "С утра пораньше", "Early start", listOf(1, 10, 30, 100), Triple("дело до десяти", "дела до десяти", "дел до десяти"), "task before ten" to "tasks before ten") { it.early },
        Ladder("ontime", 8, "Домой вовремя", "Home on time", listOf(1, 5, 20, 50, 100), Triple("вечер", "вечера", "вечеров"), "evening" to "evenings") { it.onTime.size },
        Ladder("folders", 9, "Проект сдан", "Project delivered", listOf(1, 3, 10, 25), Triple("проект", "проекта", "проектов"), "project" to "projects") { it.foldersClosed },
        Ladder("briefs", 10, "Летучки", "Briefings", listOf(1, 10, 30, 100, 250), Triple("летучка", "летучки", "летучек"), "briefing" to "briefings") { it.s.briefs.size },
        Ladder("archive", 11, "Не забыто", "Not forgotten", listOf(1, 5, 15, 40), TASKS.first, TASKS.second) { it.archiveDone },
        Ladder("streak", 12, "Без простоев", "No downtime", listOf(3, 5, 10, 20, 40, 60), Triple("рабочий день подряд", "рабочих дня подряд", "рабочих дней подряд"), "workday in a row" to "workdays in a row") { it.streak },
        Ladder("big", 13, "Большие дела", "Big jobs", listOf(1, 5, 20, 50), Triple("дело от двух часов", "дела от двух часов", "дел от двух часов"), "2-hour job" to "2-hour jobs") { it.big },
        Ladder("reviews", 14, "Планёрки", "Reviews", listOf(1, 4, 12, 26, 52), Triple("планёрка", "планёрки", "планёрок"), "review" to "reviews") { it.s.reviews.size },
        Ladder("staff", 15, "Штат", "The staff", listOf(2, 4, 6, 10, 16, 24), Triple("сотрудник", "сотрудника", "сотрудников"), "member of staff" to "members of staff") { b -> b.staff.count { it.hatched } },
    )

    val all: List<Stamp> = ladders.flatMap { l -> l.goals.mapIndexed { i, g -> Stamp(l, i, g) } }
    val byId = all.associateBy { it.id }

    fun earned(b: Book): List<Stamp> = ladders.flatMap { l -> val v = l.value(b); l.goals.mapIndexedNotNull { i, g -> if (v >= g) Stamp(l, i, g) else null } }
    /** The count without the staff ladder (the Accountant grows from stamps, and the staff ladder counts him). */
    fun earnedCount(b: Book): Int = ladders.filter { it.id != "staff" }.sumOf { l -> val v = l.value(b); l.goals.count { v >= it } }

    /** Ladders with the next stamp on each and how far it is. */
    fun next(b: Book): List<Triple<Ladder, Int, Float>> = ladders.mapNotNull { l ->
        val v = l.value(b); val g = l.goals.firstOrNull { it > v } ?: return@mapNotNull null
        val prev = l.goals.lastOrNull { it <= v } ?: 0
        Triple(l, g, ((v - prev).toFloat() / (g - prev)).coerceIn(0f, 1f))
    }
}

/** A decoration for the office. [x], [y] place its bottom centre on the scene (fractions); [w] its width. */
data class Decor(val id: String, val ru: String, val en: String, val price: Int, val level: Int, val x: Float, val y: Float, val w: Float, val back: Boolean = false) {
    val title get() = tr(ru, en)
}

object Decors {
    val all = listOf(
        Decor("ficus", "Фикус в кадке", "Potted ficus", 60, 1, .06f, .995f, .14f),
        Decor("lamp", "Зелёная лампа", "Banker's lamp", 80, 1, .36f, .548f, .07f, back = true),
        Decor("globe", "Глобус", "Globe", 100, 2, .74f, .548f, .07f, back = true),
        Decor("samovar", "Самовар", "Samovar", 160, 3, .67f, .372f, .065f, back = true),
        Decor("cabinet", "Картотека", "Filing cabinet", 140, 2, .245f, .67f, .07f, back = true),
        Decor("coatrack", "Вешалка со шляпой", "Coat rack", 120, 2, .955f, .995f, .09f),
        Decor("fan", "Вентилятор", "Desk fan", 90, 2, .66f, .548f, .055f, back = true),
        Decor("map", "Старая карта", "Old map", 130, 3, .085f, .245f, .085f, back = true),
        Decor("typewriter", "Печатная машинка", "Typewriter", 180, 4, .47f, .548f, .09f, back = true),
        Decor("radio", "Ламповое радио", "Tube radio", 200, 5, .335f, .372f, .065f, back = true),
        Decor("armchair", "Кожаное кресло", "Leather armchair", 220, 5, .93f, .80f, .15f),
        Decor("cactus", "Кактус", "Cactus", 50, 1, .555f, .548f, .035f, back = true),
        Decor("books", "Книжный шкафчик", "Little bookcase", 150, 4, .37f, .995f, .1f),
        Decor("clock", "Часы с маятником", "Pendulum clock", 120, 2, .745f, .45f, .06f, back = true),
        Decor("painting", "Картина с лесом", "Forest painting", 110, 3, .085f, .168f, .085f, back = true),
        Decor("lights", "Гирлянда", "Fairy lights", 70, 1, .50f, .115f, .34f, back = true),
    )
    val byId = all.associateBy { it.id }
    /** Shine ink: recolours a member of staff in rare colours. */
    const val SHINY = 300
}
