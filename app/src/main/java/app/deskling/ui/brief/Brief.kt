package app.deskling.ui.brief

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Parse
import app.deskling.domain.Say
import app.deskling.domain.count
import app.deskling.domain.minsShort
import app.deskling.domain.fmtDayShort
import app.deskling.domain.monthShort
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Pic
import app.deskling.ui.art.eggOf
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Page
import app.deskling.ui.components.Popup
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.DatePick
import app.deskling.ui.tasks.Pill
import app.deskling.ui.tasks.Slip
import app.deskling.ui.tasks.dayTitle
import app.deskling.ui.tasks.meta
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth

/** A page's picture: the banner with rounded corners at the top of its content. */
@Composable
fun PagePic(art: String) {
    val img = app.deskling.ui.art.Art.get(LocalContext.current, art) ?: return
    androidx.compose.foundation.Image(img, null, Modifier.fillMaxWidth().height(96.dp).padding(bottom = 10.dp).clip(RoundedCornerShape(10.dp)),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
}

/** Who speaks at the top of a step. */
@Composable
private fun Says(b: Book, who: String, text: String, frame: Int = 3) {
    val m = b.posts.first { it.kind.id == who }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        if (m.hatched || who == "secretary") Creature(who, frame, 84.dp, shiny = m.shiny) else Pic(eggOf(who), 50.dp)
        Text(Say.g(text), style = T.hand, modifier = Modifier.weight(1f).padding(start = 8.dp, bottom = 10.dp))
    }
}

@Composable
private fun Steps(n: Int, cur: Int) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(n) { Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(if (it <= cur) C.acc else C.track)) }
    }
}

// ---------------- the morning briefing ----------------

/**
 * «Летучка»: the morning with the Secretary. First the inbox one slip at a time (a day, a tray, a folder, how long – or away with it);
 * then today against the free hours; then the frog. Each step can be skipped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BriefingPage(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var step by remember { mutableIntStateOf(if (b.inbox.isEmpty()) 1 else 0) }
    Page(tr("Утренняя летучка", "Morning briefing"), { nav.pop() }) {
        PagePic("banner_brief")
        Steps(3, step)
        when (step) {
            0 -> Inbox(b, onEnd = { step = 1 })
            1 -> {
                val sh = b.sheet(b.today)
                val cap = if (sh.left >= 0) sh.left else sh.free
                Says(b, "clockmaker", if (b.todayList.isEmpty()) tr("На сегодня ничего. Свободно ${minsShort(cap)}.", "Nothing for today. ${minsShort(cap)} free.")
                    else if (sh.planned > cap) tr("План ${minsShort(sh.planned)}, а свободно ${minsShort(cap)}. Что-то придётся перенести.", "${minsShort(sh.planned)} planned but only ${minsShort(cap)} free. Something has to move.")
                    else tr("План ${minsShort(sh.planned)} из ${minsShort(cap)} свободных. Влезает.", "${minsShort(sh.planned)} planned of ${minsShort(cap)} free. It fits."), if (sh.planned > cap) 3 else 4)
                b.todayList.forEach { t ->
                    Column(Modifier.padding(bottom = 8.dp)) {
                        Slip(b, t) { nav.push(Screen.TaskEdit(t.id)) }
                        if (!b.hot(t)) Row(Modifier.padding(top = 4.dp, start = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(tr("на завтра", "tomorrow"), false, icon = "ic_calendar") { c.write { moveTo(t, b.today + 1) } }
                            Pill(tr("без даты", "no date"), false, icon = "ic_tray") { c.write { saveTask(t.copy(day = 0, time = -1)) } }
                        }
                    }
                }
                val moves = b.unload(b.today)
                if (moves.isNotEmpty()) Ghost(tr("Перенести лишнее (${moves.size})", "Move the extra (${moves.size})"), Modifier.fillMaxWidth()) { c.write { unload(moves) } }
                Spacer(Modifier.height(12.dp))
                Btn(tr("Дальше: трудное дело", "Next: the hardest task"), Modifier.fillMaxWidth()) { step = 2 }
            }
            else -> {
                Says(b, "secretary", tr("Какое дело сегодня самое трудное или неприятное? Начни с него – дальше будет легче.", "Which task today is the hardest? Start with it – the rest gets easier."))
                val list = b.todayList
                if (list.isEmpty()) Text(tr("На сегодня нет дел – трудных тоже.", "No tasks today – no hard ones either."), style = T.small)
                list.forEach { t ->
                    val on = t.frog == b.today
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).card(color = if (on) C.okSoft else C.card).tap { c.write { setFrog(if (on) null else t) } }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pic("ic_frog", 30.dp, grey = !on)
                        Text(t.title, style = T.bodyB, modifier = Modifier.padding(start = 8.dp).weight(1f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Btn(tr("Летучка окончена", "Briefing over"), Modifier.fillMaxWidth()) {
                    c.write { val first = b.today !in b.s.briefs; briefed(); if (first) say(tr("+3 скрепки за летучку", "+3 paperclips for the briefing")) }
                    nav.pop()
                }
            }
        }
    }
}

/** The inbox, one slip at a time. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Inbox(b: Book, onEnd: () -> Unit) {
    val c = LocalContext.current.container
    val list = b.inbox
    var t by remember(list.firstOrNull()?.id) { mutableStateOf(list.firstOrNull()) }
    var pick by remember { mutableStateOf<String?>(null) }
    var wait by remember { mutableStateOf("") }
    val cur = t
    if (cur == null) {
        Says(b, "secretary", tr("Входящие разобраны!", "The inbox is clear!"), 4)
        Btn(tr("Дальше: план на сегодня", "Next: today's plan"), Modifier.fillMaxWidth()) { onEnd() }
        return
    }
    Says(b, "secretary", tr("Во входящих ${list.size}. Разберём по одному: куда это?", "${list.size} in the inbox. One by one: where does this go?"))
    // the slip, big
    Column(Modifier.fillMaxWidth().rotate(-.6f).card(color = Color(0xFFFFFBEF)).padding(16.dp)) {
        Text(cur.title, style = T.h2.copy(color = Color(0xFF2B2418)))
        val m = meta(b, cur)
        if (m.isNotEmpty()) Text(m, style = T.mono, modifier = Modifier.padding(top = 4.dp))
    }
    fun done(f: suspend app.deskling.AppContainer.() -> Unit) { c.write { f() } }
    Text(tr("КУДА ЕГО", "WHERE IT GOES"), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    app.deskling.ui.tasks.Choices(listOf<@Composable (Modifier) -> Unit>(
        { m -> app.deskling.ui.tasks.Choice("ic_calendar", tr("Сегодня", "Today"), fmtDayShort(b.today), false, m, C.acc) { done { moveTo(cur, b.today) } } },
        { m -> app.deskling.ui.tasks.Choice("ic_calendar", tr("Завтра", "Tomorrow"), fmtDayShort(b.today + 1), false, m) { done { moveTo(cur, b.today + 1) } } },
        { m -> app.deskling.ui.tasks.Choice("ic_calendar", tr("На понедельник", "Monday"), fmtDayShort(Parse.nextWeekday(b.today, 1)), false, m) { done { moveTo(cur, Parse.nextWeekday(b.today, 1)) } } },
        { m -> app.deskling.ui.tasks.Choice("ic_board", tr("Другой день", "Another day"), tr("выбрать в календаре", "pick it"), false, m) { pick = "day" } },
        { m -> app.deskling.ui.tasks.Choice("ic_tray", tr("Без даты", "No date"), tr("в любой день", "any day"), false, m) { done { saveTask(cur.copy(inbox = false)) } } },
        { m -> app.deskling.ui.tasks.Choice("prop_drawer", tr("Отложить", "Put off"), tr("до нужного месяца", "till a month"), false, m) { pick = "shelf" } },
        { m -> app.deskling.ui.tasks.Choice("ic_envelope", tr("Поручить", "Hand off"), tr("и ждать ответа", "and wait"), false, m, C.blue) { pick = "wait" } },
        { m -> app.deskling.ui.tasks.Choice("ic_scroll", tr("Когда-нибудь", "Someday"), tr("идея без срока", "an idea"), false, m) { done { someday(cur) } } },
        { m -> app.deskling.ui.tasks.Choice("prop_basket", tr("В корзину", "Drop it"), tr("уже не нужно", "not needed"), false, m, C.bad) { done { drop(cur) } } },
    ))
    Text(tr("СРОЧНОСТЬ И ВРЕМЯ", "URGENCY AND TIME"), style = T.sec, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill(tr("срочно", "urgent"), cur.urgent, C.bad, icon = "prop_tray_hot") { t = cur.copy(urgent = !cur.urgent); c.write { saveTask(cur.copy(urgent = !cur.urgent)) } }
        Pill(tr("важно", "important"), cur.important, C.gold, icon = "prop_tray_main") { t = cur.copy(important = !cur.important); c.write { saveTask(cur.copy(important = !cur.important)) } }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(15, 30, 60, 120, 240).forEach { m -> app.deskling.ui.tasks.EstTile(m, minsShort(m), cur.estimate == m) { t = cur.copy(estimate = m); c.write { saveTask(cur.copy(estimate = m)) } } }
    }
    if (b.folders.any { it.closed == 0L }) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        b.folders.filter { it.closed == 0L }.forEach { f ->
            Row(Modifier.clip(RoundedCornerShape(8.dp)).background(if (cur.folderId == f.id) Color(0xFF000000 or f.color).copy(alpha = .25f) else C.card).border(1.dp, C.line, RoundedCornerShape(8.dp))
                .tap { t = cur.copy(folderId = f.id); c.write { saveTask(cur.copy(folderId = f.id)) } }.padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Mini(f.species, 22.dp); Text(f.title, style = T.smallB, modifier = Modifier.padding(start = 3.dp))
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Ghost(tr("Пропустить входящие", "Skip the inbox"), Modifier.fillMaxWidth(), small = true) { onEnd() }

    when (pick) {
        "day" -> DatePick(b, b.today) { d -> pick = null; if (d != null) done { moveTo(cur, d) } }
        "shelf" -> Popup({ pick = null }) {
            Text(tr("До какого месяца?", "Till which month?"), style = T.h2)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val m0 = YearMonth.from(LocalDate.ofEpochDay(b.today)).plusMonths(1)
                (0 until 12).forEach { i -> val m = m0.plusMonths(i.toLong()); Pill(monthShort(m.monthValue), false) { pick = null; done { shelve(cur, m.atDay(1).toEpochDay()) } } }
            }
        }
        "wait" -> Popup({ pick = null }) {
            Text(tr("Кому поручить или от кого ждём?", "Who gets it, or who are we waiting for?"), style = T.h2)
            Field(wait, { wait = it }, tr("Петров, бухгалтерия…", "Peters, accounts…"), Modifier.fillMaxWidth().padding(top = 10.dp), autoFocus = true)
            Spacer(Modifier.height(12.dp))
            Btn(tr("Поручить", "Hand off"), Modifier.fillMaxWidth(), enabled = wait.isNotBlank()) { val w = wait.trim(); pick = null; wait = ""; done { saveTask(cur.copy(waitFor = w, inbox = false)) } }
        }
    }
}

// ---------------- the Friday review ----------------

/**
 * «Пятничная планёрка» with the Accountant: the week's totals, the overdue tails, the Courier's waiting list,
 * the Archivist's someday drawer, and what matters next week. Closing it gives a box of paperclips and grows the Accountant.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewPage(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var step by remember { mutableIntStateOf(0) }
    val mon = Parse.nextWeekday(b.today, 1)
    Page(tr("Пятничная планёрка", "Friday review"), { nav.pop() }) {
        PagePic("banner_review")
        Steps(5, step)
        when (step) {
            0 -> {
                val w = b.doneIn(b.week, b.week + 6)
                Says(b, "accountant", tr("Неделя: ${count(w.size, "дело", "дела", "дел", "task", "tasks")}, трудных первыми ${w.count { b.frogEaten(it) }}, честных дней ${b.honest.count { it >= b.week }}.",
                    "The week: ${count(w.size, "дело", "дела", "дел", "task", "tasks")}, ${w.count { b.frogEaten(it) }} hardest first, ${b.honest.count { it >= b.week }} honest days."), 3)
                w.groupBy { it.folderId }.forEach { (fid, l) ->
                    val f = b.folderById[fid]
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Mini(f?.species ?: "secretary", 26.dp)
                        Text(f?.title ?: tr("Без папки", "No folder"), style = T.body, modifier = Modifier.weight(1f).padding(start = 6.dp))
                        Text("${l.size}", style = T.bodyB)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Btn(tr("Дальше: хвосты", "Next: overdue"), Modifier.fillMaxWidth()) { step = 1 }
            }
            1 -> {
                Says(b, "secretary", if (b.overdueList.isEmpty()) tr("Хвостов нет. Чисто!", "No overdue tasks. All clear!") else tr("Хвосты недели. Что с ними делаем?", "The week's overdue tasks. What do we do with them?"), if (b.overdueList.isEmpty()) 4 else 3)
                b.overdueList.forEach { t ->
                    Column(Modifier.padding(bottom = 10.dp)) {
                        Slip(b, t) { nav.push(Screen.TaskEdit(t.id)) }
                        FlowRow(Modifier.padding(top = 4.dp, start = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Pill(tr("на понедельник", "to Monday"), false, icon = "ic_calendar") { c.write { moveTo(t, mon).let { if (t.deadline in 1 until mon) saveTask(it.copy(deadline = 0)) } } }
                            Pill(tr("без даты", "no date"), false, icon = "ic_tray") { c.write { saveTask(t.copy(day = 0, time = -1, deadline = 0)) } }
                            Pill(tr("когда-нибудь", "someday"), false, icon = "ic_scroll") { c.write { someday(t.copy(deadline = 0)) } }
                            Pill(tr("в корзину", "drop"), false, C.bad, icon = "prop_basket") { c.write { drop(t) } }
                        }
                    }
                }
                Btn(tr("Дальше: ждём ответа", "Next: waiting"), Modifier.fillMaxWidth().padding(top = 6.dp)) { step = 2 }
            }
            2 -> {
                Says(b, "courier", if (b.waiting.isEmpty()) tr("Никого не ждём.", "We're not waiting on anyone.") else tr("Вот кого мы ждём. Ответили?", "Here's who we're waiting on. Did they answer?"))
                b.waiting.forEach { t ->
                    Column(Modifier.padding(bottom = 10.dp)) {
                        Slip(b, t) { nav.push(Screen.TaskEdit(t.id)) }
                        Row(Modifier.padding(top = 4.dp, start = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(tr("ответили – готово", "answered – done"), false, icon = "ic_stamp", color = C.acc) { c.write { complete(t) } }
                            Pill(tr("напомнить в пн", "nudge on Monday"), false, icon = "ic_bell") { c.write { moveTo(t, mon) } }
                        }
                    }
                }
                Btn(tr("Дальше: когда-нибудь", "Next: someday"), Modifier.fillMaxWidth().padding(top = 6.dp)) { step = 3 }
            }
            3 -> {
                Says(b, "archivist", if (b.someday.isEmpty() && b.shelf.isEmpty()) tr("В архиве пусто.", "The archive is empty.") else tr("Заглянем в архив. Может, что-то пора достать?", "Let's look in the archive. Time to take anything out?"))
                b.someday.forEach { t ->
                    Column(Modifier.padding(bottom = 10.dp)) {
                        Slip(b, t) { nav.push(Screen.TaskEdit(t.id)) }
                        Row(Modifier.padding(top = 4.dp, start = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(tr("в план на неделю", "plan it next week"), false, C.acc, icon = "ic_calendar") { c.write { moveTo(t, mon) } }
                            Pill(tr("выбросить", "drop"), false, C.bad, icon = "prop_basket") { c.write { drop(t) } }
                        }
                    }
                }
                if (b.shelf.isNotEmpty()) Text(tr("Отложено ещё ${b.shelf.size} – Архивариус вернёт их сам, когда придёт месяц.", "${b.shelf.size} more are shelved – the Archivist will bring them back himself."), style = T.small, modifier = Modifier.padding(bottom = 8.dp))
                Btn(tr("Дальше: главное", "Next: what matters"), Modifier.fillMaxWidth().padding(top = 6.dp)) { step = 4 }
            }
            else -> {
                Says(b, "secretary", tr("Что главное на следующей неделе? Отметь до трёх дел – положу их в лоток «Главное» на понедельник.", "What matters next week? Mark up to three – I'll put them in «What matters» for Monday."))
                val pool = (b.tray(app.deskling.domain.Tray.MAIN) + b.anytime + b.soon.filter { it.day in mon..mon + 6 }).distinctBy { it.id }.take(15)
                var picked by remember { mutableStateOf(setOf<Long>()) }
                pool.forEach { t ->
                    val on = t.id in picked
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).card(color = if (on) C.goldSoft else C.card).tap { picked = if (on) picked - t.id else if (picked.size < 3) picked + t.id else picked }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(if (on) C.gold else C.track))
                        Text(t.title, style = T.bodyB, modifier = Modifier.padding(start = 8.dp).weight(1f))
                    }
                }
                if (pool.isEmpty()) Text(tr("Пока нечего выбрать – запиши, что предстоит.", "Nothing to pick yet – jot down what's coming."), style = T.small)
                Spacer(Modifier.height(12.dp))
                Btn(tr("Планёрка окончена", "Review over"), Modifier.fillMaxWidth()) {
                    val chosen = pool.filter { it.id in picked }
                    c.write {
                        chosen.forEach { saveTask(it.copy(important = true, day = if (it.day == 0L || it.day < mon) mon else it.day, inbox = false)) }
                        val first = b.week !in b.s.reviews; reviewed(); if (first) say(tr("+10 скрепок за планёрку", "+10 paperclips for the review"))
                    }
                    nav.pop()
                }
            }
        }
    }
}

