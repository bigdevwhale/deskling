package app.deskling.domain

/**
 * The office staff. Seven posts with their own work (the Secretary is there from the first day, the others hatch
 * when their kind of work first comes up) and eighteen clerks, one per project folder.
 */
class Kind(val id: String, val ru: String, val en: String, val color: Long, val nameRu: String, val nameEn: String,
           val aboutRu: String, val aboutEn: String, val growsRu: String, val growsEn: String, val post: Boolean) {
    val title get() = tr(ru, en)
    val about get() = Say.g(tr(aboutRu, aboutEn))
    val grows get() = Say.g(tr(growsRu, growsEn))
    val defaultName get() = tr(nameRu, nameEn)
}

object Staff {
    val posts = listOf(
        Kind("secretary", "Секретарь", "Secretary", 0xC98A5A, "Тесёмка", "Tassel",
            "Записывает всё, что ты скажешь, и разбирает входящие на утренней летучке. Помнит даты лучше всех.",
            "Writes down everything you say and sorts the inbox at the morning briefing. Remembers dates better than anyone.",
            "Растёт от каждого сделанного дела и от летучек.", "Grows with every task done and every briefing.", true),
        Kind("courier", "Курьер", "Courier", 0xD9622B, "Шустрик", "Dash",
            "Носит поручения и ждёт ответов. Следит за делами, которые ты кому-то отдал{|а}.",
            "Carries errands and waits for answers. Keeps an eye on what you've handed to others.",
            "Вылупляется, когда ты впервые отдашь дело кому-то или будешь ждать ответа. Растёт, когда такие дела закрываются.",
            "Hatches the first time you hand something off or wait for an answer. Grows as those get closed.", true),
        Kind("archivist", "Архивариус", "Archivist", 0x8A8F9C, "Фолиант", "Folio",
            "Хранит отложенные дела и «когда-нибудь». В нужный месяц сам приносит папку обратно на стол.",
            "Keeps what's shelved and the someday list. When the month comes, brings the folder back to the desk himself.",
            "Вылупляется на первом отложенном деле. Растёт, когда отложенное всё-таки сделано.",
            "Hatches with the first shelved task. Grows when shelved things finally get done.", true),
        Kind("clockmaker", "Часовщик", "Clockmaker", 0x3E7C8C, "Тик", "Tick",
            "Ведёт табель: вычитает сон, еду, дорогу и отдых и не даёт впихнуть десять часов работы в четыре свободных.",
            "Keeps the timesheet: takes out sleep, meals, the commute and rest, and won't let you cram ten hours of work into four free ones.",
            "Вылупляется, когда ты оценишь время первого дела. Растёт от честных дней: план влез и выполнен.",
            "Hatches when you first estimate a task. Grows with honest days: the plan fit and got done.", true),
        Kind("accountant", "Счетовод", "Accountant", 0x5E8A4A, "Сальдо", "Tally",
            "Сводит итоги недели на пятничной планёрке и ведёт квартальный отчёт конторы.",
            "Balances the week at the Friday review and keeps the office's quarterly report.",
            "Вылупляется на первой пятничной планёрке. Растёт от планёрок и новых печатей.",
            "Hatches at the first Friday review. Grows with reviews and new stamps.", true),
        Kind("watchman", "Сторож", "Watchman", 0x4A4F7A, "Ключник", "Keys",
            "Запирает контору в конце рабочего дня и отправляет тебя домой.",
            "Locks up at the end of the working day and sends you home.",
            "Вылупляется в первый вечер, когда ты закончишь работу вовремя. Растёт от таких вечеров и от свободных выходных.",
            "Hatches the first evening you stop work on time. Grows with those evenings and with free weekends.", true),
        // #28: the grumpy one, on duty when you work late or at the weekend
        Kind("nightguard", "Ночной сторож", "Night guard", 0x6A5A78, "Бурчун", "Grumble",
            "Дежурит, когда все нормальные люди отдыхают: поздно вечером и в выходные. Ворчит, но чай заварит.",
            "On duty when sensible folk rest: late evenings and weekends. Grumbles, but makes the tea.",
            "Вылупляется, когда ты впервые поработаешь после закрытия или в выходной. Растёт от каждой переработки – и ворчит всё громче.",
            "Hatches the first time you work after closing or on a day off. Grows with every bit of overtime – and grumbles louder.", true),
    )

    private fun clerk(id: String, ru: String, en: String, c: Long, aboutRu: String, aboutEn: String) =
        Kind(id, ru, en, c, ru, en, aboutRu, aboutEn, "Растёт от сделанных дел своей папки, а за закрытый проект – особенно.",
            "Grows with the tasks done in its folder, and a lot when the project is closed.", false)

    val clerks = listOf(
        clerk("inky", "Чернильник", "Inkwell", 0x2F4A7A, "Пишет только перьевой ручкой и обижается на шариковые.", "Writes only with a dip pen and sulks at ballpoints."),
        clerk("clip", "Скрепыш", "Clipper", 0xA7B3BF, "Скрепляет всё, что плохо лежит. Иногда – себя с бумагами.", "Clips together anything lying loose. Sometimes himself to the papers."),
        clerk("stamp", "Штемпель", "Stamper", 0xB5413A, "Ставит печати ровно, по центру и с удовольствием.", "Stamps straight, in the middle, and with relish."),
        clerk("folder", "Папкин", "Folder", 0xE0A33A, "Любит, когда всё по папкам. Уши складывает так же.", "Loves things in folders. Folds his ears the same way."),
        clerk("memo", "Стикер", "Sticky", 0xF2C94C, "Всё помнит, потому что всё записывает на себе.", "Remembers everything by writing it all on himself."),
        clerk("ledger", "Гроссбух", "Ledger", 0x6B4A2E, "Солидный и основательный. Не терпит помарок.", "Solid and thorough. Can't stand a smudge."),
        clerk("seal", "Сургучик", "Wax", 0x9C2F45, "Запечатывает важное. Его хвост – личная печать.", "Seals what matters. His tail is his own seal."),
        clerk("pin", "Кнопка", "Pushpin", 0xD94F7A, "Прикалывает напоминания к доске на самом видном месте.", "Pins reminders to the board right where you'll see them."),
        clerk("twine", "Бечёвка", "Twine", 0xC2A27A, "Связывает хвосты и собирает посылки.", "Ties up loose ends and packs the parcels."),
        clerk("lamp", "Абажур", "Lampshade", 0x7FA36A, "Светит над столом допоздна, но знает меру.", "Lights the desk till late, but knows when to stop."),
        clerk("abacus", "Костяшка", "Bead", 0x8E6FB0, "Считает всё на свете и щёлкает при этом спиной.", "Counts everything and clicks his back while at it."),
        clerk("eraser", "Ластик", "Eraser", 0xE88C8C, "Стирает ошибки и никого за них не ругает.", "Rubs out mistakes and never scolds anyone for them."),
        clerk("carbon", "Копирка", "Carbon", 0x3A3A48, "Делает копии всего важного. На всякий случай.", "Keeps copies of everything important. Just in case."),
        clerk("telegram", "Телеграмма", "Telegram", 0x5FA8C8, "Говорит коротко. Только суть. Тчк.", "Speaks briefly. Just the point. Stop."),
        clerk("envelope", "Конвертик", "Envelope", 0xEDE3CF, "Хранит письма и тайны, пока не придёт время.", "Keeps letters and secrets till the time is right."),
        clerk("ruler", "Линеечка", "Ruler", 0x4FA39A, "Всё по линеечке: поля, сроки, отступы.", "Everything by the ruler: margins, deadlines, indents."),
        clerk("blotter", "Промокашка", "Blotter", 0xB8C978, "Впитывает лишнее, чтобы не размазалось.", "Soaks up the excess so nothing smears."),
        clerk("coffee", "Кофейник", "Coffee", 0x8A5A3C, "Без него ни одна планёрка не начинается.", "No meeting starts without him."),
    )
    val all = posts + clerks
    val byId = all.associateBy { it.id }
    fun of(id: String) = byId[id]

    /** Folder tab colours to pick from. */
    val colors = listOf<Long>(0xB5413A, 0xE0A33A, 0x5E8A4A, 0x3E7C8C, 0x2F4A7A, 0x8E6FB0, 0xD94F7A, 0x8A5A3C, 0x4A4F7A, 0x7FA36A)
}

/** The standard contexts of where or how a task gets done (GTD); users may add their own words. */
object Contexts {
    val std = listOf("calls", "computer", "errands", "office")
    /** Several contexts as one line: «звонки, в городе» (#26). */
    fun titles(s: String) = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ") { title(it) }
    fun title(id: String) = when (id) {
        "calls" -> tr("звонки", "calls"); "computer" -> tr("компьютер", "computer"); "errands" -> tr("в городе", "errands"); "office" -> tr("в офисе", "office")
        else -> id
    }
}
