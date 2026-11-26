package app.deskling.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Level
import app.deskling.domain.Quests
import app.deskling.domain.Say
import app.deskling.domain.fmtDay
import app.deskling.domain.minsShort
import app.deskling.domain.monthName
import app.deskling.domain.tr
import app.deskling.domain.weekday
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Ico
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Office
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Slip
import app.deskling.ui.tasks.dayTitle
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate

// ---------------- Сегодня ----------------

/** «Сегодня»: the date, one word from the Secretary, whether the day fits, and today's tasks. Nothing else. */
@Composable
fun TodayScreen(b: Book, nav: Nav) {
    var showDone by remember { mutableStateOf(false) }
    val list = b.todayList
    val sh = b.sheet(b.today)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(weekday(b.today).replaceFirstChar { it.uppercase() }, style = T.title)
                    Text(fmtDay(b.today), style = T.small)
                }
                Box(Modifier.size(40.dp).clip(CircleShape).tap { nav.push(Screen.Settings) }, contentAlignment = Alignment.Center) { Icon(Icons.GEAR, C.mute, 22.dp) }
            }
        }
        item {
            // the Secretary at the top of the day, saying one thing in a bubble; the day's progress under it
            Hello(b, nav, sh)
        }
        if (list.isEmpty()) item {
            Text(if (b.doneToday.isEmpty()) tr("На сегодня ничего нет.", "Nothing for today.") else tr("Всё на сегодня сделано.", "All done for today."),
                style = T.h3.copy(color = C.mute), modifier = Modifier.padding(vertical = 30.dp))
        }
        items(list, key = { it.id }) { t -> Slip(b, t, showDay = b.overdue(t)) { nav.push(Screen.TaskEdit(t.id)) } }
        if (b.doneToday.isNotEmpty()) {
            item {
                Text((if (showDone) "▾ " else "▸ ") + tr("Сделано: ${b.doneToday.size}", "Done: ${b.doneToday.size}"), style = T.smallB.copy(color = C.mute),
                    modifier = Modifier.padding(top = 10.dp).tap { showDone = !showDone }.padding(vertical = 6.dp))
            }
            if (showDone) items(b.doneToday.sortedByDescending { it.done }, key = { "d${it.id}" }) { t -> Slip(b, t, compact = true) { nav.push(Screen.TaskEdit(t.id)) } }
        }
    }
}

/** The Secretary (alive, breathing) and a speech bubble: one word for the day, the stamps done so far, and whether the day fits. */
@Composable
private fun Hello(b: Book, nav: Nav, sh: app.deskling.domain.Sheet) {
    val done = b.doneToday.size; val total = done + b.todayList.size
    val shadow = C.shadow; val card = C.card
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
        app.deskling.ui.art.Creature("secretary", if (done > 0 && b.todayList.isEmpty()) 4 else if (b.running != null) 3 else if (b.night) 5 else 2, 84.dp)
        Column(Modifier.weight(1f).padding(start = 4.dp, bottom = 10.dp).drawBehind {
            // the bubble, with its little tail pointing at the pet
            drawRoundRect(shadow, Offset(0f, 2.dp.toPx()), size, CornerRadius(18.dp.toPx()))
            drawRoundRect(card, Offset.Zero, size, CornerRadius(18.dp.toPx()))
            val p = androidx.compose.ui.graphics.Path().apply { moveTo(0f, size.height - 22.dp.toPx()); lineTo(-9.dp.toPx(), size.height - 8.dp.toPx()); lineTo(14.dp.toPx(), size.height - 12.dp.toPx()); close() }
            drawPath(p, card)
        }.tap { if (b.inbox.isNotEmpty()) nav.tab = 1 }.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(Say.g(greeting(b)), style = T.body)
            if (total > 0) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(C.track)) {
                    if (done > 0) Box(Modifier.weight(done.toFloat()).fillMaxSize().clip(RoundedCornerShape(50)).background(C.stamp))
                    if (total - done > 0) Spacer(Modifier.weight((total - done).toFloat()))
                }
                Text("  $done / $total", style = T.smallB.copy(color = C.mute))
            }
            if (sh.planned > 0) Text((if (sh.fits) "⏳ " + tr("влезает: ", "fits: ") else "⏳ " + tr("многовато: ", "a lot: ")) +
                tr("дел на ${minsShort(sh.planned)}, свободно ${minsShort(maxOf(0, sh.left))}", "${minsShort(sh.planned)} planned, ${minsShort(maxOf(0, sh.left))} free"),
                style = T.small.copy(color = if (sh.fits) C.ok else C.gold), modifier = Modifier.padding(top = 6.dp).tap { nav.tab = 1; nav.view = 4 })
        }
    }
}

private fun greeting(b: Book): String = when {
    b.running != null -> tr("Часы идут – работаем. Я рядом.", "The clock is running – let's work. I'm here.")
    b.inbox.isNotEmpty() -> tr("Неразобранных записей: ${b.inbox.size}. Они во вкладке «Дела».", "${b.inbox.size} unsorted in «Tasks».")
    b.frog?.open == true -> tr("Начни с трудного: «${b.frog.title}».", "Start with the hardest: «${b.frog.title}».")
    b.todayList.isEmpty() && b.doneToday.isNotEmpty() -> tr("Всё сделано. Можно выдохнуть!", "All done. Breathe out!")
    b.todayList.isEmpty() -> tr("Свободный день. Запиши, если что-то вспомнится.", "A free day. Jot down anything that comes up.")
    else -> tr("Дел на сегодня: ${b.todayList.size}. Начнём?", "${b.todayList.size} for today. Shall we start?")
}

// ---------------- Дела ----------------

/** The lists of «Дела», as sections of one page. */
private class Part(val id: String, val title: String, val tasks: List<Task>, val open: Boolean)

/**
 * «Дела»: all the tasks on one page, in sections that fold (the inbox and what's coming open, the rest closed).
 * One switch on top changes the view: the list, the trays, the board, the month, the timesheet.
 */
@Composable
fun AllTasksScreen(b: Book, nav: Nav) {
    var pick by remember { mutableStateOf(false) }
    val views = listOf(tr("Список", "List"), tr("Лотки", "Trays"), tr("Доска", "Board"), tr("Месяц", "Month"), tr("Табель", "Timesheet"))
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Дела", "Tasks"), style = T.title, modifier = Modifier.weight(1f))
            Row(Modifier.clip(RoundedCornerShape(50)).background(C.card).tap { pick = true }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(views[nav.view], style = T.smallB)
                Text("  ▾", style = T.small)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (nav.view) {
                0 -> TaskList(b, nav)
                else -> app.deskling.ui.desk.DeskView(b, nav, nav.view - 1)
            }
        }
    }
    if (pick) app.deskling.ui.components.Sheet({ pick = false }) {
        Text(tr("Как показать дела", "How to show the tasks"), style = T.h2)
        Spacer(Modifier.height(8.dp))
        listOf(Triple("ic_tray", views[0], tr("все дела по разделам", "everything, by section")), Triple("prop_tray_hot", views[1], tr("срочно и важно – матрица Эйзенхауэра", "urgent and important – Eisenhower")),
            Triple("ic_board", views[2], tr("ждёт · в работе · готово", "to do · doing · done")), Triple("ic_calendar", views[3], tr("дела на календаре", "tasks on a calendar")),
            Triple("prop_candle", views[4], tr("сколько свободных часов и влезает ли план", "free hours and whether the plan fits"))).forEachIndexed { i, (ic, t, sub) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (i == nav.view) C.accSoft else Color.Transparent).tap { nav.view = i; pick = false }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                app.deskling.ui.art.Pic(ic, 34.dp)
                Column(Modifier.padding(start = 12.dp)) { Text(t, style = T.bodyB); Text(sub, style = T.small) }
            }
        }
    }
}

@Composable
private fun TaskList(b: Book, nav: Nav) {
    val parts = listOf(
        Part("inbox", tr("Входящие", "Inbox"), b.inbox, true),
        Part("today", tr("Сегодня", "Today"), b.todayList, false),
        Part("soon", tr("Скоро", "Upcoming"), b.soon, true),
        Part("any", tr("Без даты", "Anytime"), b.anytime, true),
        Part("wait", tr("Жду ответа", "Waiting for"), b.waiting, false),
        Part("shelf", tr("Отложено", "Put off"), b.shelf, false),
        Part("someday", tr("Когда-нибудь", "Someday"), b.someday, false),
        Part("done", tr("Сделано", "Done"), b.done.sortedByDescending { it.done }.take(100), false),
    ).filter { it.tasks.isNotEmpty() }
    val openIds = rememberSaveable { mutableStateOf(parts.filter { it.open }.map { it.id }.toSet()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (parts.isEmpty()) item { Text(tr("Дел пока нет. Запиши первое внизу.", "No tasks yet. Jot the first one down below."), style = T.h3.copy(color = C.mute), modifier = Modifier.padding(vertical = 30.dp)) }
        parts.forEach { p ->
            val open = p.id in openIds.value
            item(key = "h-${p.id}") {
                Row(Modifier.fillMaxWidth().tap { openIds.value = if (open) openIds.value - p.id else openIds.value + p.id }.padding(top = 12.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(p.title, style = T.h3, modifier = Modifier.weight(1f))
                    if (p.id != "done") Text("${p.tasks.size}", style = T.bodyB.copy(color = C.mute))
                    Text(if (open) "  ▾" else "  ▸", style = T.body.copy(color = C.mute))
                }
            }
            if (open) items(p.tasks, key = { "${p.id}-${it.id}" }) { t -> Slip(b, t, compact = p.id == "done") { nav.push(Screen.TaskEdit(t.id)) } }
        }
    }
}

// ---------------- Контора ----------------

/** «Контора»: the game. The office with its staff, and the six doors under it. */
@Composable
fun OfficeScreen(b: Book, nav: Nav) {
    var quests by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Level.title(b.level), style = T.title)
                Text(tr("разряд ${b.level} · штат ${b.staff.count { it.hatched }}", "grade ${b.level} · staff ${b.staff.count { it.hatched }}"), style = T.small)
            }
            app.deskling.ui.art.Pic("ic_clip", 22.dp); Text(app.deskling.domain.fmt(b.clips), style = T.bodyB)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
            Office(b, Modifier.fillMaxSize(), onMember = { nav.push(Screen.MemberPage(it.key)) }, onEgg = { nav.push(Screen.MemberPage(it.key)) }, onPile = { nav.tab = 1 })
        }
        val doors = listOf(
            Triple("bell", tr("Летучка", "Briefing"), if (b.briefDue || b.inbox.isNotEmpty()) 1 else 0) to { nav.push(Screen.Briefing) },
            Triple("ledger", tr("Планёрка", "Review"), if (b.reviewDue) 1 else 0) to { nav.push(Screen.Review) },
            Triple("scroll", tr("Задания", "Tasks"), Quests.waiting(b)) to { quests = true },
            Triple("chest", tr("Лавка", "Shop"), 0) to { nav.push(Screen.Shop) },
            Triple("stamp", tr("Штат", "Staff"), 0) to { nav.push(Screen.Staff) },
            Triple("board", tr("Отчёт", "Report"), 0) to { nav.share = true },
        )
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            doors.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (d, go) ->
                        Box(Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card).tap(go).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Ico(d.first, 30.dp)
                                Text(d.second, style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (d.third > 0) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(10.dp).clip(CircleShape).background(C.stamp))
                        }
                    }
                }
            }
        }
    }
    if (quests) QuestsSheet(b) { quests = false }
}

