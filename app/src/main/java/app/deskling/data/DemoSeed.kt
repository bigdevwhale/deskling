package app.deskling.data

import app.deskling.AppContainer
import app.deskling.domain.Book
import app.deskling.domain.Lang
import app.deskling.domain.Stamps
import app.deskling.domain.weekStart
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * Three months of an expert's office for the screenshots (demo builds only): five project folders (one handed in),
 * work done day by day with frogs, errands and a trip, and today's desk – the inbox, the plan, a trip coming up.
 */
object DemoSeed {
    private class F(val ru: String, val en: String, val species: String, val nameRu: String, val nameEn: String, val color: Long, val since: Int, val closed: Int,
                    val jobs: List<Pair<String, String>>)

    suspend fun seedIfEmpty(c: AppContainer) {
        if (c.dao.taskList().isNotEmpty() || c.dao.folderList().isNotEmpty()) return
        val ru = Lang.ru
        fun s(r: String, e: String) = if (ru) r else e
        fun s(r: Int, e: Int) = if (ru) r else e
        val t = c.clock()
        val rnd = Random(11)
        val z = ZoneId.systemDefault()
        fun ms(day: Long, min: Int) = LocalDate.ofEpochDay(day).atStartOfDay(z).toInstant().toEpochMilli() + min * 60_000L
        val folders = listOf(
            F("Экспертиза склада", "Warehouse survey", "stamp", "Штемпель", "Stamper", 0xB5413A, 80, 0, listOf(
                "Выезд на объект" to "Site visit", "Замеры в цеху №2" to "Measurements in shop 2", "Сверить чертежи" to "Check the drawings",
                "Фотофиксация трещин" to "Photograph the cracks", "Черновик заключения" to "Draft the report", "Запросить паспорт здания" to "Request the building passport")),
            F("Квартальный отчёт", "Quarterly report", "ledger", "Гроссбух", "Ledger", 0x5E8A4A, 70, 0, listOf(
                "Свести таблицу по часам" to "Total the hours sheet", "Собрать акты" to "Collect the certificates", "Графики для отчёта" to "Charts for the report",
                "Отправить черновик шефу" to "Send the draft to the boss", "Сверка с бухгалтерией" to "Reconcile with accounts")),
            F("Клиент «Северный»", "Client «Northern»", "telegram", "Телеграмма", "Telegram", 0x2F4A7A, 60, 0, listOf(
                "Позвонить по смете" to "Call about the estimate", "Ответить на письмо" to "Reply to the email", "Коммерческое предложение" to "Commercial offer",
                "Созвон с прорабом" to "Call with the site manager", "Выставить счёт" to "Send the invoice")),
            F("Конференция", "Conference", "envelope", "Конвертик", "Envelope", 0xE0A33A, 30, 0, listOf(
                "Тезисы доклада" to "Talk abstract", "Слайды" to "Slides", "Прогон доклада" to "Talk rehearsal", "Забронировать гостиницу" to "Book the hotel")),
            F("Аудит 2026", "Audit 2026", "seal", "Сургучик", "Wax", 0x8E6FB0, 95, 20, listOf(
                "Проверить договоры" to "Check the contracts", "Акт сверки" to "Reconciliation act", "Итоговая записка" to "Final memo")),
        )
        val fid = HashMap<String, Long>()
        folders.forEachIndexed { i, f ->
            fid[f.species] = c.dao.insert(Folder(title = s(f.ru, f.en), species = f.species, name = s(f.nameRu, f.nameEn), color = f.color, since = t - f.since,
                order = i, closed = if (f.closed > 0) t - f.closed else 0))
        }
        val loose = listOf("Продлить пропуск" to "Renew the pass", "Заказать картриджи" to "Order printer cartridges", "Записаться к стоматологу" to "Book the dentist",
            "Разобрать почту" to "Clear the email", "Обновить резюме" to "Update the CV", "Планёрка отдела" to "Team meeting")
        val ctxOf = { title: String -> when { title.startsWith("Позвонить") || title.startsWith("Созвон") || title.startsWith("Call") -> "calls"
            title.startsWith("Заказать") || title.startsWith("Order") -> "errands"; title.contains("письм") || title.contains("email") -> "computer"; else -> "" } }
        val all = ArrayList<Task>()
        // the past: work done on workdays (and a little on two Saturdays)
        for (back in 92 downTo 1) {
            val d = t - back
            val wd = LocalDate.ofEpochDay(d).dayOfWeek.value
            if (wd >= 6 && back != 23 && back != 51) continue
            val active = folders.filter { back <= it.since && (it.closed == 0 || back > it.closed) }
            val n = if (wd >= 6) 1 else 2 + rnd.nextInt(4)
            var frogSet = false
            repeat(n) { k ->
                val f = if (active.isNotEmpty() && rnd.nextInt(5) > 0) active.random(rnd) else null
                val (r1, e1) = f?.jobs?.random(rnd) ?: loose.random(rnd)
                val title = s(r1, e1)
                val est = listOf(15, 30, 30, 45, 60, 60, 90, 120, 180)[rnd.nextInt(9)]
                val late = rnd.nextInt(9) == 0
                val doneMin = if (late) 18 * 60 + 20 + rnd.nextInt(90) else 9 * 60 + 20 + k * 95 + rnd.nextInt(40)
                val frog = !frogSet && k == 0 && rnd.nextInt(3) > 0
                if (frog) frogSet = true
                all += Task(title = title, folderId = f?.let { fid[it.species] } ?: 0, created = ms(d - rnd.nextInt(6), 9 * 60), inbox = false, day = d,
                    estimate = est, context = ctxOf(title), urgent = rnd.nextInt(4) == 0, important = rnd.nextInt(3) == 0,
                    waitFor = if (rnd.nextInt(14) == 0) s("Петров", "Peters") else "", shelf = if (rnd.nextInt(30) == 0) d else 0,
                    done = ms(d, doneMin), doneDay = d, stage = 2, frog = if (frog) d else 0, deadline = if (rnd.nextInt(6) == 0) d + rnd.nextInt(3) else 0)
            }
        }
        // a past business trip
        all += Task(title = s("Командировка в Казань", "Business trip to Leeds"), created = ms(t - 50, 10 * 60), inbox = false, day = t - 41, until = t - 39, kind = 1,
            estimate = 0, done = ms(t - 39, 17 * 60), doneDay = t - 39, stage = 2, checks = "1" + s("Паспорт", "Passport") + "\n1" + s("Ноутбук", "Laptop"))
        // the desk today
        fun open(title: String, f: String? = null, day: Long = 0, time: Int = -1, est: Int = 0, urgent: Boolean = false, important: Boolean = false, ctx: String = "",
                 inbox: Boolean = false, deadline: Long = 0, shelf: Long = 0, someday: Boolean = false, wait: String = "", frog: Boolean = false, stage: Int = 0,
                 trip: Boolean = false, until: Long = 0, checks: String = "", created: Int = 2) =
            Task(title = title, folderId = f?.let { fid[it] } ?: 0, created = ms(t - created, 9 * 60 + 30), inbox = inbox, day = day, time = time, estimate = est, urgent = urgent,
                important = important, context = ctx, deadline = deadline, shelf = shelf, someday = someday, waitFor = wait, frog = if (frog) t else 0, stage = stage,
                kind = if (trip) 1 else 0, until = until, checks = checks, remind = if (time >= 0 && day >= t) ms(day, time) else 0)
        val mon = weekStart(t) + 7
        val firstOfNext = LocalDate.ofEpochDay(t).plusMonths(3).withDayOfMonth(1).toEpochDay()
        all += listOf(
            open(s("Позвонить заказчику по смете", "Call the client about the estimate"), "telegram", t, 11 * 60, 20, urgent = true, important = true, ctx = "calls", frog = true),
            open(s("Черновик заключения по складу", "Draft the warehouse report"), "stamp", t, -1, 120, important = true, stage = 1),
            open(s("Графики для отчёта", "Charts for the report"), "ledger", t, -1, 60, important = true, deadline = t + 3),
            open(s("Ответить бухгалтерии", "Reply to accounts"), null, t, 15 * 60, 15, urgent = true, ctx = "computer"),
            open(s("Продлить пропуск в бюро", "Renew the office pass"), null, t - 2, -1, 30, ctx = "errands"),
            open(s("Купить переходник для проектора", "Buy a projector adapter"), inbox = true, created = 0),
            open(s("Идея: шаблон для заключений", "Idea: a report template"), inbox = true, created = 1),
            open(s("Посмотреть вебинар по нормам", "Watch the webinar on regulations"), inbox = true, created = 0),
            open(s("Командировка в Казань", "Business trip to Leeds"), "envelope", t + 2, -1, 0, trip = true, until = t + 4,
                checks = "1" + s("Билеты", "Tickets") + "\n0" + s("Паспорт", "Passport") + "\n0" + s("Зарядка", "Charger") + "\n0" + s("Слайды на флешке", "Slides on a stick")),
            open(s("Прогон доклада", "Talk rehearsal"), "envelope", t + 1, 17 * 60, 60, important = true),
            open(s("Сверка с бухгалтерией", "Reconcile with accounts"), "ledger", t + 1, -1, 45),
            open(s("Созвон с прорабом", "Call with the site manager"), "telegram", t + 1, 10 * 60, 30, ctx = "calls"),
            open(s("Выставить счёт «Северному»", "Invoice «Northern»"), "telegram", mon, -1, 20, ctx = "computer"),
            open(s("Отправить отчёт шефу", "Send the report to the boss"), "ledger", 0, -1, 15, important = true, deadline = t + 6,
                // steps with a day and a due date of their own (#40), unfolded in the lists (#39)
                checks = "1" + s("Собрать замеры", "Gather the measurements") + "\n0[${t + 1}]" + s("Смета от сметчика", "The estimate from the estimator") +
                    "\n0{${t + 3}}" + s("Свести выводы", "Sum up the findings") + "\n0" + s("Вычитать и подписать", "Proofread and sign")),
            open(s("Паспорт здания", "The building passport"), "stamp", 0, -1, 0, wait = s("архив БТИ", "the land registry"), created = 9),
            open(s("Подписанный договор", "The signed contract"), "telegram", 0, -1, 0, wait = s("Петров", "Peters"), created = 5).copy(nudge = ms(t, 9 * 60)),
            open(s("Составить заключение по старому корпусу", "Write up the old building"), "stamp", shelf = firstOfNext, est = 240, created = 20),
            open(s("Курсы повышения квалификации", "A refresher course"), shelf = LocalDate.ofEpochDay(t).plusMonths(2).withDayOfMonth(1).toEpochDay(), created = 30),
            open(s("Написать статью про обследования", "Write an article on surveys"), someday = true, created = 40),
            open(s("Выучить Revit", "Learn Revit"), someday = true, created = 60),
            open(s("Обновить резюме", "Update the CV"), est = 60),
        )
        c.dao.insertTasks(all)
        // the stopwatch: two months of timed work for the clients, with stages and rates, and the call being timed right now
        val rates = mapOf("stamp" to s(2500, 40), "telegram" to s(3000, 50), "envelope" to s(1800, 30))
        c.dao.folderList().forEach { f -> rates[f.species]?.let { c.dao.update(f.copy(rate = it)) } }
        val phases = mapOf(
            "stamp" to listOf(s("Выезд", "Site visit"), s("Замеры", "Measuring"), s("Заключение", "Report")),
            "ledger" to listOf(s("Таблицы", "Sheets"), s("Сверка", "Reconciling"), s("Графики", "Charts")),
            "telegram" to listOf(s("Созвон", "Call"), s("Переписка", "Email"), s("Смета", "Estimate")),
            "envelope" to listOf(s("Слайды", "Slides"), s("Тезисы", "Abstract")),
            "seal" to listOf(s("Договоры", "Contracts"), s("Записка", "Memo")))
        val saved = c.dao.taskList()
        val nowMin = c.minute()
        val spents = ArrayList<Spent>()
        for (back in 60 downTo 0) {
            val d = t - back
            if (LocalDate.ofEpochDay(d).dayOfWeek.value >= 6) continue
            var at = 9 * 60 + 10 + rnd.nextInt(30)
            val n = if (back == 0) 2 else 2 + rnd.nextInt(3)
            repeat(n) {
                val f = folders.filter { back <= it.since && (it.closed == 0 || back > it.closed) }.randomOrNull(rnd)
                val fId = f?.let { fid[it.species] } ?: 0L
                val len = listOf(25, 40, 45, 60, 75, 90, 120, 150)[rnd.nextInt(8)]
                if (back == 0 && at + len > nowMin - 30) return@repeat
                val task = saved.filter { it.folderId == fId && fId > 0 && (it.doneDay == d || (it.open && it.created <= ms(d, 0))) }.randomOrNull(rnd)
                spents += Spent(taskId = task?.id ?: 0, folderId = fId, phase = f?.let { phases[it.species]?.random(rnd) } ?: "", start = ms(d, at), end = ms(d, at + len))
                at += len + 10 + rnd.nextInt(50)
            }
        }
        val call = saved.first { it.frog == t }
        spents += Spent(taskId = call.id, folderId = call.folderId, phase = s("Созвон", "Call"), start = ms(t, nowMin - 24) - 17_000L)
        c.dao.insertSpents(spents)
        // what was already celebrated, so the demo opens on the office, not on a pile of news
        val briefs = (1..90).map { t - it }.filter { LocalDate.ofEpochDay(it).dayOfWeek.value < 6 && rnd.nextInt(5) > 0 }.toSet() + t
        val reviews = (1..12).map { weekStart(t) - it * 7L }.filter { rnd.nextInt(4) > 0 }.toSet()
        c.settings.update { it.copy(briefs = briefs, reviews = reviews, routine = it.routine.copy(set = true, blocks = listOf(Block(s("Бассейн", "Swimming"), 19 * 60, 20 * 60 + 30, setOf(2, 4))))) }
        val b = Book(c.dao.taskList(), c.dao.folderList(), c.settings.now(), t, c.minute(), spents = c.dao.spentList(), nowMs = c.nowMs() + 3_600_000L)
        c.settings.update { st ->
            st.copy(onboarded = true, fem = ru, items = setOf("ficus", "lamp", "globe", "clock", "cabinet", "lights", "samovar", "painting", "map"), spent = 600,
                ranks = b.staff.associate { it.key to it.stage }, stamps = Stamps.earned(b).map { it.id }.toSet(),
                seen = setOf("i.today3", "i.tasks4", "i.time3", "i.office", "i.task2", "i.brief", "i.review", "i.folder", "i.staff", "i.shop", "i.routine"), bonus = 180)
        }
    }
}
