package app.deskling.ui.more

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deskling.BuildConfig
import app.deskling.container
import app.deskling.currentLanguage
import app.deskling.data.BadBackup
import app.deskling.data.Backup
import app.deskling.data.Block
import app.deskling.data.Routine
import app.deskling.domain.Book
import app.deskling.domain.Contexts
import app.deskling.domain.Decors
import app.deskling.domain.Level
import app.deskling.domain.Say
import app.deskling.domain.dayShort
import app.deskling.domain.fmt
import app.deskling.domain.hm
import app.deskling.domain.mins
import app.deskling.domain.minsShort
import app.deskling.domain.tr
import app.deskling.setLanguage
import app.deskling.ui.Nav
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Ico
import app.deskling.ui.art.Office
import app.deskling.ui.art.Pic
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.Page
import app.deskling.ui.components.Popup
import app.deskling.ui.components.Segments
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The shop: things for the office, tried on the scene before buying. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopPage(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var trying by remember { mutableStateOf<String?>(null) }
    Page(tr("Лавка", "Shop"), { nav.pop() }, action = {
        Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) { Pic("ic_clip", 26.dp); Text(fmt(b.clips), style = T.numS) }
    }) {
        val shown = if (trying != null) b.s.copy(items = b.s.items + trying!!) else b.s
        Office(Book(b.tasks, b.folders, shown, b.today, b.nowMin.coerceIn(10 * 60, 16 * 60)), Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(12.dp)))
        Text(tr("${Level.title(b.level)}, уровень ${b.level}", "${Level.title(b.level)}, level ${b.level}"), style = T.small, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            Decors.all.forEach { d ->
                val own = d.id in b.s.items; val locked = b.level < d.level; val on = trying == d.id
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) C.accSoft else C.card).border(if (on) 2.dp else 1.dp, if (on) C.acc else C.line, RoundedCornerShape(12.dp))
                    .tap { if (!own) trying = if (on) null else d.id }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Pic("decor_${d.id}", 60.dp, alpha = if (locked) .45f else 1f, grey = locked)
                    Text(d.title, style = T.tiny.copy(color = C.ink, textAlign = TextAlign.Center), maxLines = 2)
                    when {
                        own -> Text(tr("стоит", "placed"), style = T.smallB.copy(color = C.ok))
                        locked -> Text(tr("с ур. ${d.level}", "from lv ${d.level}"), style = T.smallB.copy(color = C.mute))
                        else -> Row(verticalAlignment = Alignment.CenterVertically) { Pic("ic_clip", 16.dp); Text("${d.price}", style = T.smallB.copy(color = if (b.clips >= d.price) C.ink else C.mute)) }
                    }
                }
            }
        }
        trying?.let { id -> Decors.byId[id]?.let { d ->
            val locked = b.level < d.level
            Btn(if (locked) tr("Откроется на уровне ${d.level}", "Opens at level ${d.level}") else tr("Купить «${d.title}» за ${d.price}", "Buy «${d.title}» for ${d.price}"),
                Modifier.fillMaxWidth().padding(top = 14.dp), enabled = !locked && b.clips >= d.price) {
                c.write { if (buy(id)) say(tr("Теперь в конторе: ${d.title.lowercase()}", "Now in the office: ${d.title.lowercase()}")) }; trying = null
            }
        } }
        Text(tr("Скрепки: 2 за дело, 5 за трудное дело дня, 5 за честный день, 3 за летучку, 10 за планёрку, 2 за вечер дома вовремя, 5 за печать и ещё за задания. Чернила блеска для сотрудника – в его личном деле.",
            "Paperclips: 2 per task, 5 per hardest task done first, 5 per honest day, 3 per briefing, 10 per review, 2 per evening home on time, 5 per stamp, plus tasks. Shine ink for a member of staff is in their file."),
            style = T.tiny, modifier = Modifier.padding(top = 16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPage(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var ctxAdd by remember { mutableStateOf(false) }
    Page(tr("Настройки", "Settings"), { nav.pop() }) {
        Section(tr("Мой день", "My day"))
        Tap("hourglass", tr("Сон, еда, дорога, отдых", "Sleep, meals, commute, rest"), tr("рабочие часы, встречи из календаря", "office hours, calendar meetings")) { nav.push(app.deskling.ui.Screen.Routine) }
        Section(tr("Учёт времени", "Time tracking"))
        Text(tr("Знак валюты. Ставку в час можно указать в папке – тогда часы посчитаются в деньги.", "The currency sign. Set an hourly rate in a folder and the hours turn into money."), style = T.small)
        val signs = listOf("₽", "$", "€", "£", "₸", "₴")
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val cur = app.deskling.ui.time.moneySign(b)
            signs.forEach { sg -> app.deskling.ui.tasks.Pill(sg, sg == cur) { c.write { settings.update { it.copy(money = sg) } } } }
        }
        Section(tr("Обращение", "How to address you"))
        Segments(listOf(tr("Сделал", "He"), tr("Сделала", "She")), if (b.s.fem) 1 else 0) { i -> Say.fem = i == 1; c.write { settings.update { it.copy(fem = i == 1) } } }
        Section(tr("Где или как делать", "Contexts"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Contexts.std.forEach { Text("@" + Contexts.title(it), style = T.smallB.copy(color = C.mute), modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.card2).padding(horizontal = 10.dp, vertical = 6.dp)) }
            b.s.contexts.forEach { k -> Text("@$k  ×", style = T.smallB, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.card).border(1.dp, C.line, RoundedCornerShape(8.dp))
                .tap { c.write { settings.update { it.copy(contexts = it.contexts - k) } } }.padding(horizontal = 10.dp, vertical = 6.dp)) }
            Text("+ " + tr("свой", "own"), style = T.smallB.copy(color = C.acc), modifier = Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, C.acc, RoundedCornerShape(8.dp)).tap { ctxAdd = true }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        Section(tr("Уведомления", "Notifications"))
        Toggle(tr("Утренний список", "The morning list"), tr("в начале рабочего дня: что сегодня, трудное дело дня, что вернулось из отложенного", "at opening: what's today, the hardest task, what came back from the shelf"), b.s.digest) { v -> c.write { settings.update { it.copy(digest = v) } } }
        Toggle(tr("Слово Сторожа", "The Watchman's word"), tr("в конце рабочего дня: контора закрывается", "at closing time: the office is closing"), b.s.closing) { v -> c.write { settings.update { it.copy(closing = v) } } }
        Text(tr("Напоминания о делах приходят в своё время – их настраивают в самом деле.", "Task reminders come on time – set them in the task itself."), style = T.tiny, modifier = Modifier.padding(top = 6.dp))
        Section(tr("Оформление", "Look"))
        val themes = listOf("system", "light", "dark")
        Segments(listOf(tr("Как в системе", "System"), tr("Светлая", "Light"), tr("Тёмная", "Dark")), themes.indexOf(b.s.theme).coerceAtLeast(0)) { i ->
            c.write { settings.update { it.copy(theme = themes[i]) } }
        }
        Section(tr("Язык", "Language"))
        val langs = listOf("", "ru", "en")
        Segments(listOf(tr("Как в системе", "System"), "Русский", "English"), langs.indexOf(currentLanguage()).coerceAtLeast(0)) { setLanguage(langs[it]) }
        Section(tr("Подсказки", "Hints"))
        Tap("bell", tr("Показать знакомство с экранами заново", "Show the screen introductions again"), null) { c.write { settings.update { it.copy(seen = emptySet()) }; say(tr("Подсказки вернутся", "Hints will come back")) } }
        Section(tr("Данные", "Data"))
        Text(tr("Всё, что есть в приложении, одним файлом: чтобы перенести на другой телефон или сохранить на всякий случай.",
            "Everything in the app as one file: to move to another phone or to keep just in case."), style = T.small)
        var found by remember { mutableStateOf<Backup?>(null) }
        val failed = tr("Не получилось прочитать файл", "Couldn't read the file")
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) c.write {
                val ok = runCatching { val bk = backup(); withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri)!!.use { Backup.write(app, it, bk) } } }.isSuccess
                say(if (ok) tr("Копия сохранена", "The copy is saved") else tr("Не получилось сохранить файл", "Couldn't save the file"))
            }
        }
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) c.write {
                try { found = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)!!.use { Backup.read(it) } } }
                catch (e: BadBackup) { say(if (e.newer) tr("Файл из более новой версии – обнови приложение", "The file is from a newer version – update the app") else tr("Это не копия Конторы", "This isn't a Deskling copy")) }
                catch (e: Exception) { say(failed) }
            }
        }
        Tap("folder", tr("Сохранить копию в файл", "Save a copy to a file"), tr("дела, папки, настройки", "tasks, folders, settings")) {
            runCatching { save.launch("deskling-${java.time.LocalDate.now()}.json") }.onFailure { c.say(tr("Не нашлось приложения для файлов", "No app for files was found")) }
        }
        Tap("tray", tr("Восстановить из файла", "Restore from a file"), tr("заменит всё, что есть сейчас", "replaces everything here now")) {
            runCatching { open.launch(arrayOf("*/*")) }.onFailure { c.say(tr("Не нашлось приложения для файлов", "No app for files was found")) }
        }
        found?.let { bk ->
            Popup({ found = null }) {
                Text(tr("Заменить всё этим файлом?", "Replace everything with this file?"), style = T.h3)
                Text(tr("В копии дел: ${bk.tasks.size}, папок: ${bk.folders.size}.", "It holds tasks: ${bk.tasks.size}, folders: ${bk.folders.size}."), style = T.small.copy(color = C.ink), modifier = Modifier.padding(top = 8.dp))
                Text(tr("Всё, что сейчас есть в приложении, исчезнет, и вернуть это будет нельзя.", "Everything in the app now will be gone, and there is no way back."), style = T.small, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ghost(tr("Отмена", "Cancel"), Modifier.weight(1f)) { found = null }
                    Btn(tr("Заменить", "Replace"), Modifier.weight(1f), color = C.bad, ink = Color.White) {
                        found = null
                        c.write { if (runCatching { restore(bk) }.isSuccess) { nav.stack.clear(); nav.tab = 0; say(tr("Всё на месте", "Everything is in place")) } else say(failed) }
                    }
                }
            }
        }
        Section(tr("Поддержать", "Support"))
        Text(tr("StillCraft держится на поддержке тех, кому нравятся эти приложения.", "StillCraft lives on the goodwill of people who like these apps."), style = T.small)
        Link("chest", tr("Поддержать разработку", "Support development"), null, Community.SUPPORT)
        Section("StillCraft")
        Text(tr("Контора – одно из небольших приложений StillCraft.", "Deskling is one of the small StillCraft apps."), style = T.small)
        Link("bell", tr("Сообщество в Telegram", "Telegram community"), tr("новости, обсуждения, другие приложения", "news, talk and the other apps"), Community.CHAT)
        Link("stamp", tr("Сообщить об ошибке", "Report a bug"), tr("через бота StillCraft", "through the StillCraft bot"), Community.BUG)
        Link("envelope", tr("Предложить идею", "Suggest an idea"), null, Community.IDEA)
        Link("scroll", tr("Следить за обновлениями", "Follow updates"), tr("бот напишет, когда выйдет новая версия", "the bot writes when a new version is out"), Community.FOLLOW)
        Link("desk", tr("Все приложения StillCraft", "All StillCraft apps"), null, Community.SITE)
        Link("ledger", tr("Исходный код", "Source code"), "GitHub", Community.CODE)
        Section(tr("О приложении", "About"))
        Text(tr("Контора – зверьки-секретари для рабочих дел. Всё хранится только на телефоне: без аккаунтов, рекламы и интернета. Живёт в деревне Lingvale вместе с другими питомцами.",
            "Deskling – little office creatures for your work. Everything stays on the phone: no accounts, no ads, no internet. Lives in the Lingvale village with the other pets."), style = T.small)
        Text("v" + BuildConfig.VERSION_NAME, style = T.tiny, modifier = Modifier.padding(top = 4.dp))
    }
    if (ctxAdd) {
        var w by remember { mutableStateOf("") }
        Popup({ ctxAdd = false }) {
            Text(tr("Свой контекст", "Your own context"), style = T.h2)
            Text(tr("Где или с кем делается дело: «дача», «с шефом», «в машине».", "Where or with whom: «at the cottage», «with the boss», «in the car»."), style = T.small)
            Field(w, { w = it }, tr("дача", "cottage"), Modifier.fillMaxWidth().padding(top = 10.dp), autoFocus = true)
            Spacer(Modifier.height(12.dp))
            Btn(tr("Добавить", "Add"), Modifier.fillMaxWidth(), enabled = w.isNotBlank()) { val k = w.trim().lowercase().removePrefix("@").replace(",", " ").trim(); ctxAdd = false; c.write { settings.update { it.copy(contexts = (it.contexts + k).distinct()) } } }
        }
    }
}

/**
 * The Табель's settings: when you wake and sleep, how long meals, the commute, rest and home take, the workdays and office hours,
 * own fixed blocks, and whether to read the phone calendar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutinePage(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    val ctx = LocalContext.current
    var r by remember { mutableStateOf(b.r) }
    var block by remember { mutableStateOf(false) }
    var dates by remember { mutableStateOf(false) }
    fun put(n: Routine) { r = n; c.write { settings.update { it.copy(routine = n.copy(set = true)) } } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> put(r.copy(calendar = ok)); if (!ok) c.say(tr("Без доступа календарь не прочитать", "Without access the calendar can't be read")) }
    Page(tr("Мой день", "My day"), { nav.pop() }) {
        Row(verticalAlignment = Alignment.Bottom) {
            Creature("clockmaker", 3, 80.dp)
            Text(tr("Сначала вычтем то, без чего никак, – останутся настоящие свободные часы.", "First we take out what can't be skipped – what's left are the real free hours."), style = T.handS, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
        }
        val awake = ((r.sleep - r.wake + 1440) % 1440)
        Steps(tr("Подъём", "Wake up"), hm(r.wake), { put(r.copy(wake = (r.wake - 30 + 1440) % 1440)) }) { put(r.copy(wake = (r.wake + 30) % 1440)) }
        Steps(tr("Отбой", "Bedtime"), hm(r.sleep), { put(r.copy(sleep = (r.sleep - 30 + 1440) % 1440)) }) { put(r.copy(sleep = (r.sleep + 30) % 1440)) }
        Text(tr("Сон ${mins(1440 - awake)}, бодрствуешь ${mins(awake)}", "Sleep ${mins(1440 - awake)}, awake ${mins(awake)}"), style = T.tiny, modifier = Modifier.padding(bottom = 6.dp))
        Steps(tr("Еда за день", "Meals a day"), mins(r.meals), { put(r.copy(meals = (r.meals - 15).coerceAtLeast(0))) }) { put(r.copy(meals = r.meals + 15)) }
        Steps(tr("Дорога (в рабочие дни)", "Commute (workdays)"), mins(r.road), { put(r.copy(road = (r.road - 15).coerceAtLeast(0))) }) { put(r.copy(road = r.road + 15)) }
        Steps(tr("Отдых", "Rest"), mins(r.rest), { put(r.copy(rest = (r.rest - 15).coerceAtLeast(0))) }) { put(r.copy(rest = r.rest + 15)) }
        Steps(tr("Домашние дела", "Housework"), mins(r.chores), { put(r.copy(chores = (r.chores - 15).coerceAtLeast(0))) }) { put(r.copy(chores = r.chores + 15)) }
        Steps(tr("Дело без указанного времени", "A task with no time set"), minsShort(r.guess), { put(r.copy(guess = (r.guess - 15).coerceAtLeast(15))) }) { put(r.copy(guess = r.guess + 15)) }
        Text(SectionTitle(tr("Рабочие дни", "Workdays")), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        if (r.shift.isEmpty()) app.deskling.ui.tasks.Weekdays(r.workdays) { d -> put(r.copy(workdays = if (d in r.workdays) r.workdays - d else r.workdays + d)) }
        // shifts instead of the week (#23): day / night / sleeping off / day off, 2 on 2 off, a day on and three off
        app.deskling.ui.tasks.ShiftCycle(b.today, r.shift, r.shiftFrom) { s, from ->
            // taken up today: the days gone by keep the usual week (and the stats earned by it)
            put(r.copy(shift = s, shiftFrom = from, shiftSince = when { s.isEmpty() -> 0; r.shift.isEmpty() -> b.today; else -> r.shiftSince }))
        }
        // a week that isn't always the same (#15): shifts, a working Saturday, a day off – by date
        val marked = (r.on + r.off).count { it >= b.today }
        Text((if (dates) tr("Свернуть ▴", "Less ▴") else tr("График по датам: смены, отгулы", "By date: shifts, days off") + (if (marked > 0) " · $marked" else "") + " ▾"),
            style = T.smallB.copy(color = C.acc), modifier = Modifier.padding(top = 4.dp).tap { dates = !dates }.padding(vertical = 8.dp))
        if (dates) {
            Text(tr("Нажмите на дату, чтобы сделать её рабочей или выходной. Повторы «по рабочим дням», шаги дел и Сторож будут считаться с ней.",
                "Tap a date to make it a working day or a day off. «On working days» repeats, task steps and the Watchman go by it."), style = T.tiny, modifier = Modifier.padding(bottom = 6.dp))
            app.deskling.ui.tasks.WorkMonth(b.today, r::works, r::usual, label = { d -> app.deskling.ui.tasks.shiftLetter(r.shiftOn(d)) }) { d -> put(r.mark(d, !r.works(d))) }
            if (r.on.isNotEmpty() || r.off.isNotEmpty()) Text(tr("Вернуть обычную неделю", "Back to the usual week"), style = T.smallB.copy(color = C.mute),
                modifier = Modifier.padding(top = 4.dp).tap { put(r.copy(on = emptySet(), off = emptySet())) }.padding(vertical = 8.dp))
        }
        Steps(tr("Начало рабочего дня", "The working day starts"), hm(r.open), { put(r.copy(open = (r.open - 30).coerceAtLeast(5 * 60))) }) { put(r.copy(open = (r.open + 30).coerceAtMost(r.close - 60))) }
        Steps(tr("Конец рабочего дня", "The working day ends"), hm(r.close), { put(r.copy(close = (r.close - 30).coerceAtLeast(r.open + 60))) }) { put(r.copy(close = (r.close + 30).coerceAtMost(23 * 60 + 30))) }
        Text(tr("К открытию – утренний список и летучка. После закрытия Сторож гасит лампу; дела, сделанные позже, не дают бонуса «вовремя».",
            "At opening – the morning list and briefing. At closing the Watchman puts out the lamp; work done later earns no «on time» bonus."), style = T.tiny)
        Text(SectionTitle(tr("Постоянные дела", "Fixed blocks")), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        r.blocks.forEachIndexed { i, bl ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).card().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(bl.title, style = T.bodyB)
                    Text("${hm(bl.from)}–${hm(bl.to)} · " + bl.days.sorted().joinToString(" ") { dayShort(it - 1) }, style = T.mono)
                }
                Box(Modifier.size(34.dp).clip(CircleShape).tap { put(r.copy(blocks = r.blocks.filterIndexed { k, _ -> k != i })) }, contentAlignment = Alignment.Center) { Icon(Icons.CLOSE, C.mute, 16.dp) }
            }
        }
        Ghost(tr("Добавить: спортзал, курсы, забрать детей…", "Add: the gym, a class, the school run…"), Modifier.fillMaxWidth(), small = true) { block = true }
        Text(SectionTitle(tr("Календарь телефона", "Phone calendar")), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        Toggle(tr("Вычитать встречи", "Take out meetings"), tr("события из календаря телефона уменьшат свободные часы; читаем, но ничего не пишем", "phone calendar events shrink the free hours; read only, nothing is written"), r.calendar) { v ->
            if (v && !app.deskling.data.Cal.allowed(ctx)) ask.launch(Manifest.permission.READ_CALENDAR) else put(r.copy(calendar = v))
        }
        Spacer(Modifier.height(10.dp))
        val sh = b.sheet(b.today)
        Text(tr("Сегодня свободно: ${mins(sh.free)}", "Free today: ${mins(sh.free)}"), style = T.h3)
    }
    if (block) {
        var title by remember { mutableStateOf("") }
        var from by remember { mutableStateOf(19 * 60) }
        var to by remember { mutableStateOf(20 * 60 + 30) }
        var days by remember { mutableStateOf(setOf(2, 4)) }
        Popup({ block = false }) {
            Text(tr("Постоянное дело", "A fixed block"), style = T.h2)
            Field(title, { title = it }, tr("Спортзал", "Gym"), Modifier.fillMaxWidth().padding(top = 10.dp), autoFocus = true)
            Steps(tr("С", "From"), hm(from), { from = (from - 30 + 1440) % 1440 }) { from = (from + 30) % 1440 }
            Steps(tr("До", "To"), hm(to), { to = (to - 30 + 1440) % 1440 }) { to = (to + 30) % 1440 }
            app.deskling.ui.tasks.Weekdays(days, Modifier.padding(top = 8.dp)) { d -> days = if (d in days) days - d else days + d }
            Spacer(Modifier.height(12.dp))
            Btn(tr("Добавить", "Add"), Modifier.fillMaxWidth(), enabled = title.isNotBlank() && days.isNotEmpty()) { block = false; put(r.copy(blocks = r.blocks + Block(title.trim(), from, to, days))) }
        }
    }
}

private fun SectionTitle(s: String) = s.uppercase()

@Composable
private fun Steps(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, modifier = Modifier.weight(1f))
        Box(Modifier.size(36.dp).clip(CircleShape).background(C.card2).tap(onMinus), contentAlignment = Alignment.Center) { Icon(Icons.MINUS, C.ink, 16.dp) }
        Text(value, style = T.bodyB, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp).size(76.dp, 22.dp))
        Box(Modifier.size(36.dp).clip(CircleShape).background(C.card2).tap(onPlus), contentAlignment = Alignment.Center) { Icon(Icons.PLUS, C.ink, 16.dp) }
    }
}

@Composable
private fun Toggle(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).card().tap { onChange(!on) }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, style = T.bodyB); Text(sub, style = T.small) }
        Box(Modifier.padding(start = 8.dp).size(46.dp, 26.dp).clip(RoundedCornerShape(50)).background(if (on) C.acc else C.track), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.padding(3.dp).size(20.dp).clip(CircleShape).background(Color.White))
        }
    }
}

/** Where the community lives: the StillCraft bot links carry the app's slug. */
object Community {
    private const val BOT = "https://t.me/ArcaneWhisperBot?start="
    const val SLUG = "deskling"
    const val BUG = "${BOT}bug_$SLUG"
    const val IDEA = "${BOT}wish_$SLUG"
    const val FOLLOW = "${BOT}f_$SLUG"
    const val CHAT = "https://t.me/+Q4gFEDk8O842OGVi"
    const val SUPPORT = "https://bigdevwhale.github.io/stillcraft/support/"
    const val SITE = "https://bigdevwhale.github.io/stillcraft/"
    const val CODE = "https://github.com/bigdevwhale/deskling"
}

@Composable
private fun Section(s: String) = Text(s.uppercase(), style = T.sec, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))

@Composable
private fun Link(icon: String, title: String, sub: String?, url: String) {
    val ctx = LocalContext.current
    Tap(icon, title, sub) {
        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

@Composable
private fun Tap(icon: String, title: String, sub: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).card().tap(onClick).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Ico(icon, 30.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(title, style = T.bodyB); if (sub != null) Text(sub, style = T.small) }
        Text("›", style = T.h2.copy(color = C.mute))
    }
}
