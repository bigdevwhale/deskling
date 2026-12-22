package app.deskling.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.container
import app.deskling.data.Folder
import app.deskling.data.tagsOf
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Parse
import app.deskling.domain.minsShort
import app.deskling.ui.components.lerp
import app.deskling.domain.Contexts
import app.deskling.domain.Grow
import app.deskling.domain.Staff
import app.deskling.domain.count
import app.deskling.domain.fmtDay
import app.deskling.domain.fmtDayYear
import app.deskling.domain.monthName
import app.deskling.domain.tr
import app.deskling.domain.weekday
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Pic
import app.deskling.ui.art.eggOf
import app.deskling.ui.art.frameOf
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Empty
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.Page
import app.deskling.ui.components.Popup
import app.deskling.ui.components.Section
import app.deskling.ui.components.Segments
import app.deskling.ui.components.Sheet
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate

/** The GTD lists as the drawers of a card catalogue: who minds each, and what a new slip dropped in gets. */
private class Shelf(val id: String, val title: String, val keeper: String, val tasks: List<Task>)

private fun shelves(b: Book) = listOf(
    Shelf("today", tr("Сегодня", "Today"), "secretary", b.todayList),
    Shelf("inbox", tr("Входящие", "Inbox"), "secretary", b.inbox),
    Shelf("soon", tr("Скоро", "Upcoming"), "clockmaker", b.soon),
    Shelf("any", tr("Без даты", "Anytime"), "secretary", b.anytime),
    Shelf("wait", tr("Жду", "Waiting"), "courier", b.waiting),
    Shelf("shelf", tr("Отложено", "Put off"), "archivist", b.shelf),
    Shelf("someday", tr("Когда-нибудь", "Someday"), "archivist", b.someday),
    Shelf("done", tr("Готово", "Done"), "accountant", b.done.sortedByDescending { it.done }.take(200)),
)

/**
 * «Дела»: a card catalogue of eight wooden drawers (all in sight, no sideways scrolling), the folder tabs,
 * then the open drawer: its keeper's handwritten word, a line to drop a new slip straight in, and the slips –
 * swipe right to stamp one done, left to move it on.
 */
@Composable
fun TasksScreen(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    val all = shelves(b)
    val cur = all.firstOrNull { it.id == nav.list } ?: all[0]
    var ctx by rememberSaveable { mutableStateOf("") }
    var folder by rememberSaveable { mutableStateOf(0L) }
    var more by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf<String?>(null) }
    fun later(t: Task) = c.write { postpone(t, maxOf(b.today, if (t.day > 0) t.day else b.today) + 1) }
    fun today(t: Task) = c.write { moveTo(t, b.today) }
    val main = all.take(3)
    Column(Modifier.fillMaxSize()) {
        app.deskling.ui.components.Banner("banner_tasks", tr("Дела", "Tasks"), who = "secretary", whoFrame = 3)
        // four lists in sight, the other four behind «Ещё»
        val tabs = main.map { it.title + if (it.tasks.isNotEmpty()) " ${it.tasks.size}" else "" } + listOf(if (cur in main) tr("Ещё", "More") else cur.title)
        Segments(tabs, main.indexOf(cur).let { if (it < 0) 3 else it }, Modifier.padding(horizontal = 8.dp)) { i -> if (i < 3) { nav.list = main[i].id; ctx = "" } else more = true }
        // two quiet filters: the folder, the context
        val ctxs = cur.tasks.flatMap { it.contexts }.distinct()
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter(b.folderById[folder]?.title ?: tr("Все папки", "All folders"), folder != 0L) { pick = "folder" }
            if (ctxs.isNotEmpty() || ctx.isNotEmpty()) Filter(if (ctx.isEmpty()) tr("Где угодно", "Anywhere") else "@" + Contexts.title(ctx), ctx.isNotEmpty()) { pick = "ctx" }
        }
        val list = cur.tasks.filter { (ctx.isEmpty() || ctx in it.contexts) && (folder == 0L || it.folderId == folder) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 0.dp, bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Keeper(b, cur) }
            if (cur.id !in setOf("wait", "done", "shelf")) item { QuickAdd(b, cur.id) }
            item { Hint(b, cur.id, list.isEmpty()) }
            when (cur.id) {
                "today" -> {
                    item { DayDots(b, Modifier.padding(start = 2.dp, bottom = 2.dp)) }
                    val (late, now) = list.partition { b.overdue(it) }
                    if (late.isNotEmpty()) { item { Head(tr("Хвосты", "Overdue"), C.bad) }; items(late, key = { it.id }) { t -> Slip(b, t, onLeft = { later(t) }) { nav.push(Screen.TaskEdit(t.id)) } } }
                    val (timed, loose) = now.partition { it.time >= 0 }
                    if (timed.isNotEmpty()) item { Head(tr("По часам", "By the clock")) }
                    items(timed.sortedBy { it.time }, key = { it.id }) { t -> Hour(t.time, b.nowMin) { Slip(b, t, showDay = false) { nav.push(Screen.TaskEdit(t.id)) } } }
                    if (loose.isNotEmpty()) item { Head(tr("В течение дня", "During the day")) }
                    items(loose, key = { it.id }) { t -> Slip(b, t, showDay = false) { nav.push(Screen.TaskEdit(t.id)) } }
                    if (b.doneToday.isNotEmpty()) {
                        item { Head(tr("Сделано сегодня · ${b.doneToday.size}", "Done today · ${b.doneToday.size}")) }
                        items(b.doneToday.sortedByDescending { it.done }, key = { "d${it.id}" }) { t -> Slip(b, t, compact = true) { nav.push(Screen.TaskEdit(t.id)) } }
                    }
                }
                "soon" -> list.groupBy { if (it.day > 0) it.day else it.deadline }.toSortedMap().forEach { (d, l) ->
                    item(key = "h$d") { Head(dayTitle(b, d)) }
                    items(l, key = { it.id }) { t -> Slip(b, t, showDay = false, left = tr("на день позже", "a day later"), onLeft = { later(t) }) { nav.push(Screen.TaskEdit(t.id)) } }
                }
                "shelf" -> list.groupBy { LocalDate.ofEpochDay(it.shelf).withDayOfMonth(1) }.toSortedMap().forEach { (m, l) ->
                    item(key = "h$m") { Head(monthName(m.monthValue).replaceFirstChar { it.uppercase() } + if (m.year != LocalDate.now().year) " ${m.year}" else "") }
                    items(l, key = { it.id }) { t -> Slip(b, t, left = tr("достать на сегодня", "take out today"), onLeft = { today(t) }) { nav.push(Screen.TaskEdit(t.id)) } }
                }
                "done" -> list.groupBy { it.doneDay }.toSortedMap(compareByDescending { it }).forEach { (d, l) ->
                    item(key = "h$d") { Head(dayTitle(b, d)) }
                    items(l, key = { it.id }) { t -> Slip(b, t, compact = true) { nav.push(Screen.TaskEdit(t.id)) } }
                }
                else -> items(list, key = { it.id }) { t -> Slip(b, t, left = tr("на сегодня", "today"), onLeft = { today(t) }) { nav.push(Screen.TaskEdit(t.id)) } }
            }
        }
    }
    if (more) Sheet({ more = false }) {
        Text(tr("Другие списки", "Other lists"), style = T.title)
        Spacer(Modifier.height(8.dp))
        all.drop(3).forEach { s ->
            val m = b.posts.first { it.kind.id == s.keeper }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (s == cur) C.accSoft else Color.Transparent).tap { nav.list = s.id; ctx = ""; more = false }
                .padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (m.hatched) Mini(s.keeper, 36.dp, shiny = m.shiny) else Pic(eggOf(s.keeper), 30.dp)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(s.title, style = T.bodyB)
                    Text(when (s.id) { "any" -> tr("без срока, на любой свободный час", "no date, any free hour"); "wait" -> tr("отдано другим, жду ответа", "handed off, waiting"); "shelf" -> tr("отложено до нужного месяца", "put off till a month")
                        "someday" -> tr("идеи без срока", "ideas with no date"); else -> tr("что уже сделано", "what is done") }, style = T.small)
                }
                if (s.id != "done") Text("${s.tasks.size}", style = T.bodyB.copy(color = C.mute))
            }
        }
    }
    when (pick) {
        "folder" -> Sheet({ pick = null }) {
            Text(tr("Папка", "Folder"), style = T.title); Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().tap { folder = 0; pick = null }.padding(10.dp)) { Text(tr("Все папки", "All folders"), style = T.bodyB) }
            b.folders.filter { it.closed == 0L }.forEach { f ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (folder == f.id) C.accSoft else Color.Transparent).tap { folder = f.id; pick = null }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Mini(f.species, 30.dp, shiny = f.shiny)
                    Text(f.title, style = T.bodyB, modifier = Modifier.weight(1f).padding(start = 10.dp))
                    Text(tr("открыть", "open"), style = T.smallB.copy(color = C.acc), modifier = Modifier.tap { pick = null; nav.push(Screen.FolderPage(f.id)) }.padding(6.dp))
                }
            }
            Ghost(tr("+ Новая папка", "+ New folder"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) { pick = null; nav.push(Screen.FolderEdit()) }
        }
        "ctx" -> Sheet({ pick = null }) {
            Text(tr("Где или как", "Where or how"), style = T.title); Spacer(Modifier.height(8.dp))
            (listOf("") + cur.tasks.flatMap { it.contexts }.distinct()).forEach { k ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (ctx == k) C.accSoft else Color.Transparent).tap { ctx = k; pick = null }.padding(12.dp)) {
                    Text(if (k.isEmpty()) tr("Где угодно", "Anywhere") else "@" + Contexts.title(k), style = T.bodyB)
                }
            }
        }
    }
}

/** A quiet filter: a word and a little triangle; tinted when it filters something. */
@Composable
private fun Filter(text: String, on: Boolean, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(if (on) C.accSoft else C.track).tap(onClick).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = T.smallB.copy(color = if (on) C.acc else C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(" ▾", style = T.small)
    }
}

/** Who minds the open drawer says a word about it, by hand. */
@Composable
private fun Keeper(b: Book, s: Shelf) {
    val m = b.posts.first { it.kind.id == s.keeper }
    val n = s.tasks.size
    val text = when (s.id) {
        "today" -> if (n == 0) tr("На сегодня пусто – самое время для «когда-нибудь».", "Nothing today – a good time for «someday».")
            else tr("Сегодня ${count(n, "дело", "дела", "дел", "task", "tasks")}, около ${minsShort(b.sheet(b.today).planned)} работы.", "$n today, about ${minsShort(b.sheet(b.today).planned)} of work.")
        "inbox" -> if (n == 0) tr("Входящие разобраны. Чистый стол!", "The inbox is clear. A clean desk!") else tr("Не разобрано: $n. Разложим на летучке?", "Unsorted: $n. Sort them at the briefing?")
        "soon" -> tr("Что впереди, по дням. Смахни влево – на день позже.", "What is ahead, day by day. Swipe left – a day later.")
        "any" -> tr("Без даты, на любой свободный час. Смахни влево – на сегодня.", "No date, any free hour. Swipe left – today.")
        "wait" -> if (n == 0) tr("Никого не жду.", "Not waiting on anyone.") else tr("Жду ответов: $n. Напомню в пятницу.", "Waiting on $n. I will bring it up on Friday.")
        "shelf" -> tr("Отложенные дела. Верну каждое, когда придёт его месяц.", "Put-off tasks. I will bring each back when its month comes.")
        "someday" -> tr("Идеи без срока. Загляну сюда на планёрке.", "Ideas with no date. I will look in at the review.")
        else -> tr("Всего сделано: ${b.done.size}. Так держать!", "Done in all: ${b.done.size}. Keep it up!")
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (m.hatched) Mini(s.keeper, 34.dp, shiny = m.shiny) else Pic(eggOf(s.keeper), 28.dp)
        Text(app.deskling.domain.Say.g(text), style = T.handS.copy(color = C.mute), modifier = Modifier.padding(start = 6.dp))
    }
}

/** A line to drop a new slip straight into the open drawer; the words are read as in «Записать». */
@Composable
private fun QuickAdd(b: Book, list: String) {
    val c = LocalContext.current.container
    var text by remember(list) { mutableStateOf("") }
    fun add() {
        if (text.isBlank()) return
        val line = text; text = ""
        c.write {
            var d = Parse.read(line, b.today, b.nowMin)
            d = when (list) {
                "today" -> if (d.day == 0L && d.shelf == 0L && !d.someday) d.copy(day = b.today) else d
                "soon" -> if (d.day == 0L && d.deadline == 0L) d.copy(day = b.today + 1) else d
                "someday" -> d.copy(someday = true)
                else -> d
            }
            var t = fromDraft(d, inboxOnly = list == "inbox")
            if (list == "any") t = t.copy(inbox = false)
            saveTask(t)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Field(text, { text = it }, when (list) { "today" -> tr("+ дело на сегодня", "+ a task for today"); "soon" -> tr("+ на завтра или на дату", "+ for tomorrow or a date")
            "someday" -> tr("+ идея на когда-нибудь", "+ an idea for someday"); else -> tr("+ записать сюда", "+ jot down here") }, Modifier.weight(1f))
        if (text.isNotBlank()) Box(Modifier.size(42.dp).clip(CircleShape).tap { add() }, contentAlignment = Alignment.Center) { Icon(Icons.PLUS, C.acc, 22.dp) }
    }
}

fun dayTitle(b: Book, d: Long): String = when (d - b.today) {
    0L -> tr("Сегодня", "Today"); 1L -> tr("Завтра", "Tomorrow"); -1L -> tr("Вчера", "Yesterday")
    else -> "${fmtDayYear(d)}, ${weekday(d)}".replaceFirstChar { it.uppercase() }
}

@Composable
private fun Head(text: String, color: Color = C.mute) = Text(text.uppercase(), style = T.sec.copy(color = color), modifier = Modifier.padding(top = 8.dp, start = 2.dp))

/** What the drawer is for, said once by whoever minds it; shown when the drawer is empty. */
@Composable
private fun Hint(b: Book, id: String, empty: Boolean) {
    if (!empty) return
    val (who, text) = when (id) {
        "today" -> "secretary" to tr("На сегодня пусто. Нажми «Записать» внизу – и скажи, что надо сделать.", "Nothing for today. Tap «Jot down» below and say what needs doing.")
        "inbox" -> "secretary" to tr("Входящие пусты. Всё без даты попадает сюда, а на летучке мы его разбираем.", "The inbox is empty. Anything without a date lands here, and we sort it at the briefing.")
        "soon" -> "clockmaker" to tr("Здесь будут дела с датой и сроком – по дням.", "Dated tasks and deadlines will be here, day by day.")
        "any" -> "secretary" to tr("Дела без даты, которые можно сделать в любой день.", "Tasks without a date, to do any day.")
        "wait" -> "courier" to tr("Пусто. Когда отдашь дело кому-то или будешь ждать ответа – напиши «жду ответа от Ивана», и я прослежу.", "Nothing here. When you hand something off or wait for an answer, write «waiting for Ivan» and I'll keep an eye on it.")
        "shelf" -> "archivist" to tr("Ничего не отложено. Напиши «напомнить в марте» – отложу и верну в нужный месяц.", "Nothing shelved. Write «in March» and I'll put it away and bring it back that month.")
        "someday" -> "archivist" to tr("«Когда-нибудь» – для идей без срока. Загляну сюда на пятничной планёрке.", "«Someday» is for ideas with no date. I'll look in here at the Friday review.")
        else -> "accountant" to tr("Сделанное будет копиться здесь.", "What's done piles up here.")
    }
    Row(Modifier.fillMaxWidth().padding(top = 30.dp), verticalAlignment = Alignment.CenterVertically) {
        val m = b.posts.first { it.kind.id == who }
        if (m.hatched) Creature(who, 2, 84.dp) else Pic(eggOf(who), 50.dp)
        Text(app.deskling.domain.Say.g(text), style = T.handS.copy(color = C.mute), modifier = Modifier.padding(start = 10.dp))
    }
}

/** The project folders as tabs sticking up out of a box; the last tab opens a new folder. */
@Composable
private fun Folders(b: Book, nav: Nav) {
    val open = b.folders.filter { it.closed == 0L }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(top = 2.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom) {
        open.forEach { f ->
            val col = Color(0xFF000000 or f.color)
            val n = b.open.count { it.folderId == f.id }
            Row(Modifier.drawBehind {
                val p = Path().apply { moveTo(0f, size.height); lineTo(6.dp.toPx(), 0f); lineTo(size.width - 6.dp.toPx(), 0f); lineTo(size.width, size.height); close() }
                drawPath(p, col.copy(alpha = .22f)); drawRect(col, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx()))
            }.tap { nav.push(Screen.FolderPage(f.id)) }.padding(start = 10.dp, end = 12.dp, top = 3.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Mini(f.species, 22.dp, shiny = f.shiny)
                Text(f.title, style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 3.dp))
                if (n > 0) Text(" $n", style = T.tiny)
            }
        }
        Row(Modifier.clip(RoundedCornerShape(6.dp)).border(1.dp, C.line, RoundedCornerShape(6.dp)).tap { nav.push(Screen.FolderEdit()) }.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.PLUS, C.mute, 14.dp)
            Text(tr("папка", "folder"), style = T.smallB.copy(color = C.mute), modifier = Modifier.padding(start = 3.dp))
        }
    }
}

// ---------------- a folder ----------------

/** A project folder: its clerk, its tasks, its board; a project can be handed in («Сдать проект») and the clerk keeps the credit. */
@Composable
fun FolderPage(id: Long, b: Book, nav: Nav) {
    val c = LocalContext.current.container
    val f = b.folderById[id] ?: run { nav.pop(); return }
    val m = b.clerks.first { it.folder?.id == id }
    val tasks = b.inFolder(f)
    val open = tasks.filter { it.open }.sortedBy { if (it.day > 0) it.day else Long.MAX_VALUE }
    val done = tasks.filter { !it.open }.sortedByDescending { it.done }
    var closing by remember { mutableStateOf(false) }
    var showDone by remember { mutableStateOf(false) }
    val worked = b.spents.filter { it.folderId == id }.sumOf { b.mins(it) }
    Page(f.title, { nav.pop() }, action = {
        Box(Modifier.size(44.dp).clip(CircleShape).tap { nav.push(Screen.FolderEdit(id)) }, contentAlignment = Alignment.Center) { Icon(Icons.EDIT, C.ink, 20.dp) }
    }) {
        val col = Color(0xFF000000 or f.color)
        Row(Modifier.fillMaxWidth().card(color = col.copy(alpha = .12f)).tap { nav.push(Screen.MemberPage(m.key)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (m.hatched) Creature(f.species, frameOf(m.stage, b.mood(m)), 96.dp, shiny = m.shiny) else Pic(eggOf(f.species), 70.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(m.name, style = T.h2)
                Text(if (m.hatched) Grow.name(m.stage) else tr("Вылупится с первым сделанным делом папки", "Hatches with the folder's first task done"), style = T.small)
                if (f.closed > 0) Text(tr("Проект сдан ${fmtDay(f.closed)}", "Delivered on ${fmtDay(f.closed)}"), style = T.smallB.copy(color = C.stamp), modifier = Modifier.padding(top = 4.dp))
                else Text(tr("${open.size} в работе · ${done.size} готово", "${open.size} open · ${done.size} done"), style = T.smallB, modifier = Modifier.padding(top = 4.dp))
                if (worked > 0) Text("⏱ " + app.deskling.ui.time.hrs(worked) + (app.deskling.ui.time.money(b, worked, f.rate)?.let { " · $it" } ?: ""), style = T.small.copy(color = col))
            }
        }
        if (f.tagList.isNotEmpty()) Text(f.tagList.joinToString("  ") { "#$it" }, style = T.smallB.copy(color = C.mute), modifier = Modifier.padding(top = 10.dp))
        if (f.note.isNotBlank()) Text(f.note, style = T.hand, modifier = Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(tr("Дело в папку", "Add a task"), Modifier.weight(1f), small = true) { nav.push(Screen.TaskEdit(folder = id)) }
            Ghost(tr("Доска", "Board"), Modifier.weight(1f), small = true) { nav.boardFolder = id; nav.tab = 1; nav.view = 2; nav.stack.clear() }
        }
        if (open.isNotEmpty()) { Section(tr("В работе", "Open")); Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { open.forEach { t -> Slip(b, t) { nav.push(Screen.TaskEdit(t.id)) } } } }
        if (done.isNotEmpty()) Text((if (showDone) "▾ " else "▸ ") + tr("Сделано: ${done.size}", "Done: ${done.size}"), style = T.bodyB.copy(color = C.mute),
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp).tap { showDone = !showDone }.padding(vertical = 8.dp))
        if (done.isNotEmpty() && showDone) { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { done.take(30).forEach { t -> Slip(b, t, compact = true) { nav.push(Screen.TaskEdit(t.id)) } } } }
        if (open.isEmpty() && done.isEmpty()) Empty(tr("Папка пуста. Добавь дело или напиши «#${f.title}» в строке записи.", "The folder is empty. Add a task or write «#${f.title}» when jotting down."))
        Memos(b, id)
        Spacer(Modifier.height(16.dp))
        if (f.closed == 0L) Ghost(tr("Сдать проект", "Hand in the project"), Modifier.fillMaxWidth(), color = C.stamp) { closing = true }
        else Ghost(tr("Вернуть проект в работу", "Reopen the project"), Modifier.fillMaxWidth()) { c.write { saveFolder(f.copy(closed = 0)) } }
    }
    if (closing) Popup({ closing = false }) {
        Text(tr("Сдать проект?", "Hand in the project?"), style = T.h2)
        Text(tr("Папка уйдёт в архив, а ${m.name} получит премию: +${Grow.FOLDER} опыта. Открытые дела останутся в списках.",
            "The folder goes to the archive and ${m.name} gets a bonus: +${Grow.FOLDER} experience. Open tasks stay on the lists."), style = T.body, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(14.dp))
        Btn(tr("Сдать", "Hand in"), Modifier.fillMaxWidth(), color = C.stamp) { closing = false; c.write { saveFolder(f.copy(closed = clock())); say(tr("Проект «${f.title}» сдан!", "Project «${f.title}» delivered!")) } }
    }
}

/** A new folder or its edit: title, tab colour, the clerk and their name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderEditPage(id: Long, b: Book, nav: Nav) {
    val c = LocalContext.current.container
    val old = b.folderById[id]
    val used = b.folders.filter { it.closed == 0L && it.id != id }.map { it.species }.toSet()
    var title by rememberSaveable { mutableStateOf(old?.title ?: "") }
    var species by rememberSaveable { mutableStateOf(old?.species ?: (Staff.clerks.firstOrNull { it.id !in used } ?: Staff.clerks[0]).id) }
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var color by rememberSaveable { mutableStateOf(old?.color ?: Staff.colors[b.folders.size % Staff.colors.size]) }
    var note by rememberSaveable { mutableStateOf(old?.note ?: "") }
    var rate by rememberSaveable { mutableStateOf(old?.rate?.takeIf { it > 0 }?.toString() ?: "") }
    var tags by rememberSaveable { mutableStateOf(old?.tagList?.joinToString(", ") ?: "") }
    var steps by rememberSaveable { mutableStateOf(b.s.folderLists[id.toString()]?.takeIf { b.s.list(it) != null } ?: "") }
    var del by remember { mutableStateOf(false) }
    val kind = Staff.of(species)!!
    Page(if (old == null) tr("Новая папка", "New folder") else tr("Папка", "Folder"), { nav.pop() }) {
        Text(tr("Проект или большая тема: «Отчёт за квартал», «Ремонт», «Клиент Иванов».", "A project or a big topic: «Quarterly report», «Renovation», «Client Ivanov»."), style = T.small)
        Field(title, { title = it }, tr("Название", "Title"), Modifier.fillMaxWidth().padding(top = 10.dp), autoFocus = old == null)
        Section(tr("Цвет закладки", "Tab colour"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Staff.colors.forEach { col ->
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF000000 or col)).border(3.dp, if (col == color) C.ink else Color.Transparent, CircleShape).tap { color = col })
            }
        }
        Section(tr("Делопроизводитель", "The clerk"))
        // the folder's clerk in its rare colours, as everywhere else (#36): the form used to show the plain one
        val shiny = old?.shiny == true && species == old.species
        Row(verticalAlignment = Alignment.CenterVertically) {
            Creature(species, 2, 90.dp, shiny = shiny)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(kind.title, style = T.h3)
                Text(kind.about, style = T.small)
                if (shiny) Text(tr("✦ Редкий окрас – так этот делопроизводитель выглядит везде.", "✦ Rare colours – this is how this clerk looks everywhere."), style = T.smallB.copy(color = C.gold), modifier = Modifier.padding(top = 4.dp))
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Staff.clerks.forEach { k ->
                val on = k.id == species
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(if (on) C.accSoft else C.card).border(if (on) 2.dp else 1.dp, if (on) C.acc else C.line, RoundedCornerShape(10.dp))
                    .tap { species = k.id; if (name.isBlank() || Staff.clerks.any { it.defaultName == name }) name = "" }, contentAlignment = Alignment.Center) {
                    Mini(k.id, 44.dp, dim = false, shiny = old?.shiny == true && k.id == old.species)
                    if (k.id in used && !on) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(8.dp).clip(CircleShape).background(C.mute))
                }
            }
        }
        Field(name, { name = it }, tr("Имя: ${kind.defaultName}", "Name: ${kind.defaultName}"), Modifier.fillMaxWidth().padding(top = 10.dp))
        Field(note, { note = it }, tr("Заметка к проекту (необязательно)", "A note on the project (optional)"), Modifier.fillMaxWidth().padding(top = 8.dp), single = false)
        // tags: several folders counted together on the «Время» tab («клиенты», «продвижение»)
        Field(tags, { tags = it }, tr("Теги через запятую: клиенты, продвижение", "Tags, comma-separated: clients, promotion"), Modifier.fillMaxWidth().padding(top = 8.dp))
        val mine = tagsOf(tags).map { it.lowercase() }.toSet()
        val known = b.knownTags.filter { it.lowercase() !in mine }
        if (known.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            known.forEach { t ->
                Text("+ #$t", style = T.smallB.copy(color = C.mute), modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, C.line, RoundedCornerShape(50))
                    .tap { tags = (tagsOf(tags) + t).joinToString(", ") }.padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
        // for the «Время» tab: hours turn into money
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(rate, { v -> rate = v.filter { it.isDigit() }.take(7) }, tr("Ставка в час (необязательно)", "Hourly rate (optional)"), Modifier.weight(1f), number = true)
            Text("  " + app.deskling.ui.time.moneySign(b) + tr(" / ч", " / h"), style = T.bodyB.copy(color = C.mute))
        }
        // the steps every new task here starts with
        Section(tr("Пункты для новых дел", "Steps for new tasks"))
        if (b.s.lists.isEmpty()) Text(tr("Сохрани пункты любого дела готовым списком (Пункты → «Сохранить как готовый список»), и его можно будет выбрать здесь: новые дела папки получат его сами.",
            "Save any task's steps as a ready list (Checklist → «Save as a ready list») and pick it here: the folder's new tasks get it by themselves."), style = T.small)
        else FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("без пунктов", "none"), steps.isEmpty()) { steps = "" }
            b.s.lists.forEach { l -> Pill(l.name + " \u00B7 " + l.items.size, steps.equals(l.name, true), icon = "prop_letter") { steps = l.name } }
        }
        Spacer(Modifier.height(16.dp))
        Btn(tr("Сохранить", "Save"), Modifier.fillMaxWidth(), enabled = title.isNotBlank()) {
            val f = (old ?: Folder(title = "", species = species, name = "", color = color, since = c.clock())).copy(title = title.trim(), species = species,
                name = name.trim().ifBlank { kind.defaultName }, color = color, note = note.trim(), rate = rate.toIntOrNull() ?: 0,
                tags = tagsOf(tags).joinToString(", "))
            val st = steps
            c.write { val nid = saveFolder(f); setFolderList(nid, st); if (old == null) { nav.replace(Screen.FolderPage(nid)) } else nav.pop() }
        }
        if (old != null) Ghost(tr("Удалить папку", "Delete the folder"), Modifier.fillMaxWidth().padding(top = 8.dp), color = C.bad) { del = true }
    }
    if (del && old != null) Popup({ del = false }) {
        Text(tr("Удалить папку?", "Delete the folder?"), style = T.h2)
        Text(tr("Дела останутся, просто без папки. ${old.name} уйдёт из штата.", "The tasks stay, just without a folder. ${old.name} leaves the staff."), style = T.body, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(14.dp))
        Btn(tr("Удалить", "Delete"), Modifier.fillMaxWidth(), color = C.bad) { del = false; c.write { deleteFolder(old) }; nav.stack.clear() }
    }
}



/** A line of the timetable: the hour on the left, a rail with a bead (filled once the hour has passed), the slip. */
@Composable
private fun Hour(min: Int, now: Int, content: @Composable () -> Unit) {
    val past = min <= now
    val rail = C.line; val bead = if (past) C.stamp else C.acc
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(app.deskling.domain.hm(min), style = T.smallB.copy(color = if (past) C.mute else C.ink), modifier = Modifier.width(44.dp))
        Box(Modifier.width(14.dp).height(60.dp).drawBehind {
            drawLine(rail, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.dp.toPx())
            drawCircle(bead, 5.dp.toPx(), Offset(size.width / 2, size.height / 2))
        })
        Box(Modifier.weight(1f).padding(start = 6.dp)) { content() }
    }
}
