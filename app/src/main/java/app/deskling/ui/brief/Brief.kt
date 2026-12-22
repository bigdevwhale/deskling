package app.deskling.ui.brief

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Parse
import app.deskling.domain.Say
import app.deskling.domain.dayShort
import app.deskling.domain.fmtDayShort
import app.deskling.domain.minsShort
import app.deskling.domain.monthShort
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Art
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Pic
import app.deskling.ui.art.eggOf
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Page
import app.deskling.ui.components.Popup
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Choice
import app.deskling.ui.tasks.Choices
import app.deskling.ui.tasks.DatePick
import app.deskling.ui.tasks.Pill
import app.deskling.ui.tasks.Things
import app.deskling.ui.tasks.clerkOf
import app.deskling.ui.tasks.clerkShiny
import app.deskling.ui.theme.C
import app.deskling.ui.theme.Serif
import app.deskling.ui.theme.T
import app.deskling.ui.time.hrs
import java.time.LocalDate
import java.time.YearMonth

/** A page's picture: the banner with rounded corners at the top of its content (still used by a few pages). */
@Composable
fun PagePic(art: String) {
    val img = Art.get(LocalContext.current, art) ?: return
    androidx.compose.foundation.Image(img, null, Modifier.fillMaxWidth().height(96.dp).padding(bottom = 10.dp).clip(RoundedCornerShape(10.dp)),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
}

// ---------------- the pieces both meetings are made of ----------------

/** Who speaks: the member of staff, and what they say in a speech bubble. */
@Composable
private fun Says(b: Book, who: String, text: String, frame: Int = 3) {
    val m = b.posts.first { it.kind.id == who }
    val card = C.card; val shadow = C.shadow
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.Bottom) {
        if (m.hatched || who == "secretary") Creature(who, frame, 92.dp, shiny = m.shiny) else Pic(eggOf(who), 56.dp)
        Column(Modifier.weight(1f).padding(start = 8.dp, bottom = 22.dp).drawBehind {
            drawRoundRect(shadow, Offset(0f, 2.dp.toPx()), size, CornerRadius(18.dp.toPx()))
            drawRoundRect(card, Offset.Zero, size, CornerRadius(18.dp.toPx()))
            drawPath(Path().apply { moveTo(0f, size.height - 26.dp.toPx()); lineTo(-10.dp.toPx(), size.height - 6.dp.toPx()); lineTo(16.dp.toPx(), size.height - 12.dp.toPx()); close() }, card)
        }.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(Say.g(text), style = T.hand.copy(fontSize = 20.sp, lineHeight = 23.sp))
        }
    }
}

/** «Шаг 2 из 4 · План на сегодня» and a bar of the steps. */
@Composable
private fun StepHead(n: Int, cur: Int, title: String) {
    Text(tr("ШАГ ${cur + 1} ИЗ $n · ", "STEP ${cur + 1} OF $n · ") + title.uppercase(), style = T.sec, modifier = Modifier.padding(bottom = 6.dp))
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(n) { Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(50)).background(if (it <= cur) C.acc else C.track)) }
    }
}

/** A task as a big sheet of paper: its folder's colour on top, the folder, the title large, the little things. Slides in when it changes. */
@Composable
private fun Paper(b: Book, t: Task) {
    val f = b.folderOf(t)
    val tint = f?.let { Color(0xFF000000 or it.color) } ?: C.acc
    val a = remember(t.id) { Animatable(0f) }
    LaunchedEffect(t.id) { a.animateTo(1f, tween(260)) }
    val shadow = C.shadow
    Column(Modifier.fillMaxWidth().graphicsLayer { translationX = (1 - a.value) * 80.dp.toPx(); alpha = a.value; rotationZ = -.6f }
        .drawBehind { drawRoundRect(shadow, Offset(0f, 3.dp.toPx()), size, CornerRadius(18.dp.toPx())) }
        .clip(RoundedCornerShape(18.dp)).background(C.card).drawBehind { drawRect(tint, Offset.Zero, Size(size.width, 6.dp.toPx())) }
        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mini(clerkOf(b, t), 26.dp, shiny = clerkShiny(b, t))
            Text(f?.title ?: tr("Без папки", "No folder"), style = T.smallB.copy(color = tint), modifier = Modifier.padding(start = 6.dp))
        }
        Text(t.title, style = T.title.copy(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 27.sp), maxLines = 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp))
        Box(Modifier.padding(top = 4.dp)) { Things(b, t, showDay = true, overdue = b.overdue(t)) }
    }
}

/** What can be done with the task on the table: a picture, two words, a hint. */
private class Act(val icon: String, val title: String, val sub: String?, val color: Color? = null, val go: () -> Unit)

/**
 * One task at a time: the sheet on the table, how many are left, and the choices as big tiles. A choice deals with the task
 * and the next one slides in. [extra] goes between the sheet and the choices.
 */
@Composable
private fun Sorter(b: Book, list: List<Task>, acts: (Task) -> List<Act>, empty: @Composable () -> Unit, extra: @Composable (Task) -> Unit = {}) {
    var handled by remember { mutableStateOf(setOf<Long>()) }
    val total = remember { list.size }
    val left = list.filter { it.id !in handled }
    val cur = left.firstOrNull()
    if (cur == null) { empty(); return }
    Text(tr("Осталось: ${left.size} из ${maxOf(total, left.size)}", "Left: ${left.size} of ${maxOf(total, left.size)}"), style = T.smallB.copy(color = C.mute), modifier = Modifier.padding(bottom = 8.dp))
    key(cur.id) { Paper(b, cur) }
    extra(cur)
    Spacer(Modifier.height(14.dp))
    Choices(acts(cur).map { a -> { m: Modifier -> Choice(a.icon, a.title, a.sub, false, m, a.color ?: C.acc) { a.go(); handled = handled + cur.id } } })
}

/** The end of a meeting: the member of staff glad, what came of it, the reward, one button. */
@Composable
private fun Finale(who: String, title: String, lines: List<String>, reward: String?, button: String, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Creature(who, 4, 150.dp)
        Text(title, style = T.h2.copy(fontSize = 24.sp), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(18.dp)).background(C.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lines.forEach { Text("•  $it", style = T.body) }
        }
        if (reward != null) Row(Modifier.padding(top = 14.dp).clip(RoundedCornerShape(50)).background(C.goldSoft).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Pic("ic_clip", 22.dp); Text(" $reward", style = T.bodyB.copy(color = C.gold))
        }
        Spacer(Modifier.height(20.dp))
        Btn(button, Modifier.fillMaxWidth(), onClick = onDone)
    }
}

/** A number large with its word under it. */
@Composable
private fun Stat(value: String, label: String, pic: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(C.card).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pic(pic, 30.dp)
            Spacer(Modifier.weight(1f))
            Text(value, style = T.num.copy(fontSize = 24.sp))
        }
        Text(label, style = T.small.copy(color = C.ink), modifier = Modifier.padding(top = 6.dp), maxLines = 2)
    }
}

/** Tasks as tiles with their clerks, to pick from (the hardest of the day, what matters next week). */
@Composable
private fun PickTiles(b: Book, list: List<Pair<Task, String>>, isOn: (Task, String) -> Boolean, mark: String, onTap: (Task, String) -> Unit) {
    list.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (t, step) -> // with a step it is that step of the task (#47)
                val on = isOn(t, step)
                val tint = b.folderOf(t)?.let { Color(0xFF000000 or it.color) } ?: C.acc
                Box(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().height(if (row.any { it.second.isNotEmpty() }) 126.dp else 112.dp).clip(RoundedCornerShape(16.dp)).background(if (on) C.okSoft else C.card)
                        .border(if (on) 2.dp else 0.dp, if (on) C.ok else Color.Transparent, RoundedCornerShape(16.dp)).tap { onTap(t, step) }.padding(10.dp)) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) { Mini(clerkOf(b, t), 38.dp, shiny = clerkShiny(b, t)) }
                        Text(step.ifEmpty { t.title }, style = T.smallB, maxLines = if (step.isEmpty()) 3 else 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        if (step.isNotEmpty()) Text(tr("шаг из «${t.title}»", "a step of «${t.title}»"), style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (on) Pic(mark, 34.dp, Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

// ---------------- the morning briefing ----------------

/**
 * «Летучка»: the morning with the Secretary, in four short steps. The inbox one sheet at a time; today against the free hours
 * (a bar of the day, and what to move off it); the hardest task of the day; and the end with what the day looks like now.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BriefingPage(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var step by remember { mutableIntStateOf(if (b.inbox.isEmpty()) 1 else 0) }
    val titles = listOf(tr("Входящие", "Inbox"), tr("План на сегодня", "Today's plan"), tr("Трудное дело", "The hard one"), tr("Готово", "Done"))
    Page(tr("Утренняя летучка", "Morning briefing"), { nav.pop() }) {
        StepHead(4, step, titles[step])
        when (step) {
            0 -> Inbox(b, onEnd = { step = 1 })
            1 -> Plan(b, nav, onNext = { step = 2 })
            2 -> {
                Says(b, "secretary", tr("Какое дело сегодня самое трудное или неприятное? С него и начнём – дальше будет легче.", "Which task today is the hardest? We start with it – the rest gets easier."))
                val steps = b.stepsDue.map { (t, s) -> t to s.text }.distinct().take(8)
                if (b.todayList.isEmpty() && steps.isEmpty()) Text(tr("На сегодня нет дел – трудных тоже.", "No tasks today – no hard ones either."), style = T.body.copy(color = C.mute))
                fun on(t: Task, step: String) = b.isFrog(t) && t.frogStep == step
                PickTiles(b, b.todayList.take(8).map { it to "" } + steps, ::on, "ic_frog") { t, step -> c.write { if (on(t, step)) setFrog(null) else setFrog(t, step) } }
                Spacer(Modifier.height(10.dp))
                Btn(tr("Дальше", "Next"), Modifier.fillMaxWidth()) { step = 3 }
            }
            else -> {
                val first = remember { b.today !in b.s.briefs }
                LaunchedEffect(Unit) { c.briefed() }
                val sh = b.sheet(b.today)
                Finale("secretary", tr("Летучка окончена!", "Briefing over!"), listOfNotNull(
                    tr("На сегодня: ${b.todayList.size} · примерно ${minsShort(sh.planned)}", "Today: ${b.todayList.size} · about ${minsShort(sh.planned)}"),
                    b.frog?.takeIf { it.open }?.let { tr("Начинаем с «${b.frogTitle}»", "We start with «${b.frogTitle}»") },
                    if (sh.fits) tr("День влезает в свободные часы", "The day fits the free hours") else tr("День плотный – береги силы", "A full day – pace yourself"),
                    b.inbox.size.takeIf { it > 0 }?.let { tr("Во входящих осталось $it", "$it still in the inbox") },
                ), if (first) tr("+3 скрепки", "+3 paperclips") else null, tr("К делам", "To work")) { nav.pop(); nav.tab = 0 }
            }
        }
    }
}

/** The inbox, one sheet at a time: where it goes, and whose it is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Inbox(b: Book, onEnd: () -> Unit) {
    val c = LocalContext.current.container
    var pick by remember { mutableStateOf<Pair<String, Task>?>(null) }
    var wait by remember { mutableStateOf("") }
    fun go(f: suspend app.deskling.AppContainer.() -> Unit) { c.write { f() } }
    Says(b, "secretary", if (b.inbox.isEmpty()) tr("Входящие разобраны!", "The inbox is clear!") else tr("Разберём входящие по одному. Куда это?", "Let's sort the inbox one by one. Where does this go?"),
        if (b.inbox.isEmpty()) 4 else 3)
    Sorter(b, b.inbox, acts = { t -> listOf(
        Act("ic_calendar", tr("Сегодня", "Today"), fmtDayShort(b.today), C.stamp) { go { moveTo(t, b.today) } },
        Act("ic_calendar", tr("Завтра", "Tomorrow"), fmtDayShort(b.today + 1)) { go { moveTo(t, b.today + 1) } },
        Act("ic_board", tr("Другой день", "Another day"), tr("выбрать", "pick one")) { pick = "day" to t },
        Act("ic_tray", tr("Без даты", "No date"), tr("когда будет время", "when there's time")) { go { saveTask(t.copy(inbox = false)) } },
        Act("ic_envelope", tr("Поручить", "Hand off"), tr("и ждать ответа", "and wait"), C.blue) { pick = "wait" to t },
        Act("prop_drawer", tr("Отложить", "Put off"), tr("до месяца", "till a month")) { pick = "shelf" to t },
        Act("prop_cork", tr("Когда-нибудь", "Someday"), tr("идея без срока", "an idea")) { go { someday(t) } },
        Act("prop_basket", tr("В корзину", "Drop it"), tr("уже не нужно", "not needed"), C.bad) { go { drop(t) } },
    ) }, empty = {
        Btn(tr("Дальше: план на сегодня", "Next: today's plan"), Modifier.fillMaxWidth()) { onEnd() }
    }, extra = { t ->
        // whose it is: the clients' pets
        if (b.folders.any { it.closed == 0L }) Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Чьё? ", "Whose? "), style = T.smallB.copy(color = C.mute))
            b.folders.filter { it.closed == 0L }.forEach { f ->
                val on = t.folderId == f.id
                val tint = Color(0xFF000000 or f.color)
                Row(Modifier.clip(RoundedCornerShape(50)).background(if (on) tint.copy(alpha = .2f) else C.card).border(if (on) 1.5.dp else 0.dp, if (on) tint else Color.Transparent, RoundedCornerShape(50))
                    .tap { go { saveTask(t.copy(folderId = if (on) 0 else f.id)) } }.padding(start = 3.dp, end = 10.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Mini(f.species, 24.dp, shiny = f.shiny); Text(" " + f.title, style = T.smallB, maxLines = 1)
                }
            }
        }
    })
    if (b.inbox.isNotEmpty()) Text(tr("Пропустить входящие →", "Skip the inbox →"), style = T.smallB.copy(color = C.mute), textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp).tap { onEnd() }.padding(6.dp))

    pick?.let { (k, t) ->
        when (k) {
            "day" -> DatePick(b, b.today) { d -> pick = null; if (d != null) go { moveTo(t, d) } }
            "shelf" -> Popup({ pick = null }) {
                Text(tr("До какого месяца отложить?", "Put off till which month?"), style = T.h2)
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val m0 = YearMonth.from(LocalDate.ofEpochDay(b.today)).plusMonths(1)
                    (0 until 12).forEach { i -> val m = m0.plusMonths(i.toLong()); Pill(monthShort(m.monthValue), false) { pick = null; go { shelve(t, m.atDay(1).toEpochDay()) } } }
                }
            }
            else -> Popup({ pick = null }) {
                Text(tr("Кому поручить или от кого ждём?", "Who gets it, or who are we waiting for?"), style = T.h2)
                Field(wait, { wait = it }, tr("Петров, бухгалтерия…", "Peters, accounts…"), Modifier.fillMaxWidth().padding(top = 10.dp), autoFocus = true)
                Spacer(Modifier.height(12.dp))
                Btn(tr("Поручить", "Hand off"), Modifier.fillMaxWidth(), enabled = wait.isNotBlank()) { val w = wait.trim(); pick = null; wait = ""; go { saveTask(t.copy(waitFor = w, inbox = false)) } }
            }
        }
    }
}

/** Today against the free hours: the day as a bar of its tasks with the free time marked; what doesn't fit, moves on. */
@Composable
private fun Plan(b: Book, nav: Nav, onNext: () -> Unit) {
    val c = LocalContext.current.container
    val sh = b.sheet(b.today)
    val cap = maxOf(0, if (sh.left >= 0) sh.left else sh.free)
    val over = sh.planned > cap
    Says(b, "clockmaker", when {
        b.todayList.isEmpty() && sh.tasks.isEmpty() -> tr("На сегодня ничего. Свободно ${minsShort(cap)} – можно взять что-то из «Без даты».", "Nothing for today. ${minsShort(cap)} free – take something from «Anytime».")
        over -> tr("Дел на ${minsShort(sh.planned)}, а свободно ${minsShort(cap)}. Давай что-то перенесём.", "${minsShort(sh.planned)} of tasks, ${minsShort(cap)} free. Let's move something.")
        else -> tr("Дел на ${minsShort(sh.planned)}, свободно ${minsShort(cap)}. Влезает!", "${minsShort(sh.planned)} of tasks, ${minsShort(cap)} free. It fits!")
    }, if (over) 1 else 4)
    var late by remember { mutableStateOf<Task?>(null) }
    late?.let { t ->
        // tomorrow is past the due date (#53): the date goes along, or only the work does
        Popup({ late = null }) {
            Text(tr("Завтра будет уже позже срока", "Tomorrow is past the due date"), style = T.h2)
            Text(tr("«${t.title}». Перенести срок вместе с делом? Если оставить срок как есть, дело будет считаться просроченным.", "«${t.title}». Move the due date along? If it stays, the task will count as overdue."),
                style = T.body, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            Btn(tr("Перенести вместе со сроком", "Move the due date too"), Modifier.fillMaxWidth()) { late = null; c.write { postpone(t, b.today + 1, withDue = true) } }
            app.deskling.ui.components.Ghost(tr("Срок оставить", "Keep the due date"), Modifier.fillMaxWidth().padding(top = 8.dp)) { late = null; c.write { postpone(t, b.today + 1) } }
        }
    }
    if (b.todayList.isNotEmpty() || sh.tasks.isNotEmpty()) {
        // the day as a bar: each task a block as long as it takes, the free time ends at the line
        val scale = maxOf(sh.planned, cap, 1)
        // each task by what it asks of today: only today's steps of a task laid out over days (#21);
        // the same tasks the hours above are summed from (#25): today's list and those with a step today, set for another day
        val rows = (b.todayList + sh.tasks).distinctBy { it.id }
        val tasks = rows.filter { !it.trip && it in sh.tasks && b.load(it, b.today) > 0 }
        Box(Modifier.fillMaxWidth().height(34.dp)) {
            Row(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(C.track), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                tasks.forEach { t ->
                    val tint = b.folderOf(t)?.let { Color(0xFF000000 or it.color) } ?: C.acc
                    Box(Modifier.weight(b.load(t, b.today).toFloat()).fillMaxHeight().background(tint.copy(alpha = .75f)))
                }
                if (scale > sh.planned) Spacer(Modifier.weight((scale - sh.planned).toFloat()))
            }
            // the end of the free time
            val ink = C.ink
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val x = size.width * cap / scale
                drawLine(ink, Offset(x, -4.dp.toPx()), Offset(x, size.height + 4.dp.toPx()), 2.5.dp.toPx())
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(tr("дела", "tasks"), style = T.tiny, modifier = Modifier.weight(1f))
            Text(tr("| конец свободного времени", "| end of free time"), style = T.tiny.copy(color = if (over) C.bad else C.mute))
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { t ->
                val tint = b.folderOf(t)?.let { Color(0xFF000000 or it.color) } ?: C.acc
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card).tap { nav.push(Screen.TaskEdit(t.id)) }.padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) { Mini(clerkOf(b, t), 32.dp, shiny = clerkShiny(b, t)) }
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(t.title, style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val today = if (t in sh.tasks && !t.trip) b.load(t, b.today) else 0
                        val left = b.leftover(t)
                        // where the minutes come from (#25): today's share of the whole, steps left from days gone by, a guess
                        Text("≈ " + minsShort(today) + (if (today < b.est(t)) tr(" сегодня из ${minsShort(b.est(t))}", " today of ${minsShort(b.est(t))}") else "") +
                            (if (left > 0 && today > 0) tr(" · ${minsShort(left)} – шаги прошлых дней", " · ${minsShort(left)} from steps of past days") else "") +
                            (if (today > 0 && b.guessed(t)) tr(" · время не указано, беру ${minsShort(b.est(t))}", " · no time given, taking ${minsShort(b.est(t))}") else "") +
                            (if (t.day > b.today) tr(" · шаг на сегодня", " · a step today") else ""), style = T.tiny)
                    }
                    // every one of them can go to tomorrow (#51); a task here for its step today sends on just the step
                    if (!t.trip || t in b.todayList) Text(tr("завтра →", "tomorrow →"), style = T.smallB.copy(color = C.blue),
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(C.blue.copy(alpha = .1f)).tap { if (app.deskling.domain.Moves.pastDue(t, b.today, b.today + 1)) late = t else c.write { postpone(t, b.today + 1) } }.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }
    }
    val moves = b.unload(b.today)
    if (moves.isNotEmpty()) Btn(tr("Перенести лишнее сам (${moves.size})", "Move the extra for me (${moves.size})"), Modifier.fillMaxWidth().padding(top = 12.dp), color = C.card2, ink = C.ink) { c.write { unload(moves) } }
    Spacer(Modifier.height(12.dp))
    Btn(tr("Дальше: трудное дело", "Next: the hard one"), Modifier.fillMaxWidth(), onClick = onNext)
}

// ---------------- the Friday review ----------------

/**
 * «Пятничная планёрка» with the Accountant, in six steps: the week in numbers; the overdue tails, the waiting list and the someday
 * drawer – each one sheet at a time; up to three things that matter next week; and the end with a box of paperclips.
 */
@Composable
fun ReviewPage(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var step by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf(listOf<Task>()) }
    val mon = Parse.nextWeekday(b.today, 1)
    val titles = listOf(tr("Итоги недели", "The week"), tr("Хвосты", "Overdue"), tr("Ждём ответа", "Waiting"), tr("Архив", "Archive"), tr("Главное", "What matters"), tr("Готово", "Done"))
    Page(tr("Пятничная планёрка", "Friday review"), { nav.pop() }) {
        StepHead(6, step, titles[step])
        when (step) {
            0 -> Week(b, onNext = { step = 1 })
            1 -> {
                Says(b, "secretary", if (b.overdueList.isEmpty()) tr("Хвостов нет. Чисто!", "No overdue tasks. All clear!") else tr("Хвосты недели. Что с каждым делаем?", "The week's tails. What do we do with each?"),
                    if (b.overdueList.isEmpty()) 4 else 3)
                Sorter(b, b.overdueList, acts = { t -> listOf(
                    Act("ic_calendar", tr("На понедельник", "To Monday"), fmtDayShort(mon), C.stamp) { c.write { moveTo(t, mon).let { if (t.deadline in 1 until mon) saveTask(it.copy(deadline = 0)) } } },
                    Act("ic_stamp", tr("Уже сделано", "Already done"), tr("отметить", "stamp it"), C.ok) { c.write { done(t, tr("Исполнено: ", "Done: ") + t.title) } },
                    Act("ic_tray", tr("Без даты", "No date"), tr("когда будет время", "when there's time")) { c.write { saveTask(t.copy(day = 0, time = -1, deadline = 0)) } },
                    Act("prop_cork", tr("Когда-нибудь", "Someday"), tr("без срока", "no date")) { c.write { someday(t.copy(deadline = 0)) } },
                    Act("prop_basket", tr("В корзину", "Drop it"), tr("не нужно", "not needed"), C.bad) { c.write { drop(t) } },
                ) }, empty = { Btn(tr("Дальше: ждём ответа", "Next: waiting"), Modifier.fillMaxWidth()) { step = 2 } })
            }
            2 -> {
                Says(b, "courier", if (b.waiting.isEmpty()) tr("Никого не ждём.", "We're not waiting on anyone.") else tr("Вот кого мы ждём. Ответили?", "Here's who we're waiting on. Did they answer?"),
                    if (b.waiting.isEmpty()) 4 else 3)
                Sorter(b, b.waiting, acts = { t -> listOf(
                    Act("ic_stamp", tr("Ответили", "Answered"), tr("дело закрыть", "close the task"), C.ok) { c.write { done(t, tr("Исполнено: ", "Done: ") + t.title) } },
                    Act("ic_scroll", tr("Ответ есть", "Got it"), tr("дело ещё идёт", "task goes on"), C.ok) { c.write { answer(t) } },
                    Act("ic_bell", tr("Напомнить", "Nudge"), tr("в понедельник", "on Monday")) { c.write { moveTo(t, mon) } },
                    Act("ic_envelope", tr("Ещё ждём", "Still waiting"), tr("оставить", "leave it")) {},
                    Act("prop_basket", tr("Не нужно", "Not needed"), tr("в корзину", "drop it"), C.bad) { c.write { drop(t) } },
                ) }, empty = { Btn(tr("Дальше: архив", "Next: archive"), Modifier.fillMaxWidth()) { step = 3 } })
            }
            3 -> {
                Says(b, "archivist", if (b.someday.isEmpty()) tr("В «Когда-нибудь» пусто.", "«Someday» is empty.") else tr("Заглянем в «Когда-нибудь». Может, что-то пора достать?", "Let's look in «Someday». Time to take anything out?"),
                    if (b.someday.isEmpty()) 4 else 3)
                Sorter(b, b.someday, acts = { t -> listOf(
                    Act("ic_calendar", tr("На неделю", "Next week"), tr("в план с понедельника", "plan it from Monday"), C.stamp) { c.write { moveTo(t, mon) } },
                    Act("prop_cork", tr("Пусть лежит", "Keep it"), tr("ещё не время", "not yet")) {},
                    Act("prop_basket", tr("Выбросить", "Drop it"), tr("уже не хочется", "not any more"), C.bad) { c.write { drop(t) } },
                ) }, empty = {
                    if (b.shelf.isNotEmpty()) Text(tr("Отложено до своего месяца ещё ${b.shelf.size} – Архивариус вернёт их сам.", "${b.shelf.size} more are put off till their month – the Archivist brings them back."),
                        style = T.small, modifier = Modifier.padding(bottom = 10.dp))
                    Btn(tr("Дальше: главное", "Next: what matters"), Modifier.fillMaxWidth()) { step = 4 }
                })
            }
            4 -> {
                Says(b, "secretary", tr("Что главное на следующей неделе? Выбери до трёх – поставлю их на понедельник.", "What matters next week? Pick up to three – I'll put them on Monday."))
                val pool = remember { (b.tray(app.deskling.domain.Tray.MAIN) + b.anytime + b.soon.filter { it.day in mon..mon + 6 }).distinctBy { it.id }.take(12) }
                var picked by remember { mutableStateOf(setOf<Long>()) }
                if (pool.isEmpty()) Text(tr("Пока нечего выбрать – запиши, что предстоит.", "Nothing to pick yet – jot down what's coming."), style = T.body.copy(color = C.mute))
                PickTiles(b, pool.map { it to "" }, { t, _ -> t.id in picked }, "ic_stamp") { t, _ -> picked = if (t.id in picked) picked - t.id else if (picked.size < 3) picked + t.id else picked }
                Text(tr("Выбрано ${picked.size} из 3", "${picked.size} of 3 picked"), style = T.smallB.copy(color = C.mute), modifier = Modifier.padding(vertical = 6.dp))
                Btn(tr("Готово", "Done"), Modifier.fillMaxWidth()) {
                    chosen = pool.filter { it.id in picked }
                    c.write { chosen.forEach { saveTask(it.copy(important = true, day = if (it.day == 0L || it.day < mon) mon else it.day, inbox = false)) } }
                    step = 5
                }
            }
            else -> {
                val first = remember { b.week !in b.s.reviews }
                LaunchedEffect(Unit) { c.reviewed() }
                val w = b.doneIn(b.week, b.week + 6)
                Finale("accountant", tr("Неделя закрыта!", "The week is closed!"), listOfNotNull(
                    tr("Сделано за неделю: ${w.size}", "Done this week: ${w.size}"),
                    if (chosen.isEmpty()) null else tr("Главное на понедельник: ", "What matters on Monday: ") + chosen.joinToString(", ") { "«${it.title}»" },
                    tr("Хвостов осталось: ${b.overdueList.size}", "Tails left: ${b.overdueList.size}"),
                    tr("Отдыхай в выходные – дела подождут", "Rest at the weekend – the work can wait"),
                ), if (first) tr("+10 скрепок", "+10 paperclips") else null, tr("Хороших выходных!", "Have a good weekend!")) { nav.pop() }
            }
        }
    }
}

/** The week in numbers: what was done, the hardest-first mornings, honest days, the hours logged; the days as stamps; the folders. */
@Composable
private fun Week(b: Book, onNext: () -> Unit) {
    val w = b.doneIn(b.week, b.week + 6)
    val spent = b.spentIn(b.week, b.week + 6)
    val worked = spent.sumOf { b.mins(it) }
    val earned = spent.groupBy { it.folderId }.entries.sumOf { (f, l) -> val r = b.folderById[f]?.rate ?: 0; if (r > 0) (l.sumOf { b.mins(it) } * r + 30) / 60 else 0 }
    Says(b, "accountant", if (w.isEmpty()) tr("Неделя была тихой. Бывает – отдых тоже работа.", "A quiet week. It happens – rest is work too.")
        else tr("Вот твоя неделя. Хорошо поработали!", "Here's your week. Good work!"), 4)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Stat("${w.size}", tr("дел сделано", "tasks done"), "ic_stamp", Modifier.weight(1f))
        Stat("${b.frogsIn(b.week, b.week + 6)}", tr("раз начинали с трудного", "hard ones first"), "ic_frog", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Stat("${b.honest.count { it >= b.week }}", tr("дней без перегруза", "days without overload"), "prop_candle", Modifier.weight(1f))
        Stat(if (worked > 0) minsShort(worked) else "–", if (earned > 0) app.deskling.ui.time.cash(b, earned) else tr("учтено времени", "time logged"), "ic_hourglass", Modifier.weight(1f))
    }
    // the days of the week, each with its stamps
    Row(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(18.dp)).background(C.card).padding(vertical = 10.dp)) {
        (0..6).forEach { i ->
            val d = b.week + i
            val n = b.doneByDay[d]?.size ?: 0
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(dayShort(i), style = T.tiny.copy(color = if (d == b.today) C.ink else C.mute))
                Box(Modifier.padding(top = 4.dp).size(30.dp).clip(CircleShape).background(if (n > 0) C.stamp.copy(alpha = (.25f + n * .15f).coerceAtMost(1f)) else C.track),
                    contentAlignment = Alignment.Center) {
                    if (n > 0) Text("$n", style = T.smallB.copy(color = Color.White))
                }
            }
        }
    }
    // by folder: the pets with what they did
    val byF = w.groupBy { it.folderId }.entries.sortedByDescending { it.value.size }
    if (byF.isNotEmpty()) Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        byF.forEach { (fid, l) ->
            val f = b.folderById[fid]
            Column(Modifier.width(84.dp).clip(RoundedCornerShape(16.dp)).background(C.card).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Creature(f?.species ?: "secretary", 2, 52.dp, shiny = f?.shiny ?: false)
                Text(f?.title ?: tr("Без папки", "No folder"), style = T.tiny.copy(color = C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp))
                Text(app.deskling.domain.count(l.size, "дело", "дела", "дел", "done", "done"), style = T.smallB)
                spent.filter { it.folderId == fid }.sumOf { b.mins(it) }.takeIf { it > 0 }?.let { m ->
                    Text(hrs(m), style = T.tiny)
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Btn(tr("Дальше: хвосты", "Next: overdue"), Modifier.fillMaxWidth(), onClick = onNext)
}

