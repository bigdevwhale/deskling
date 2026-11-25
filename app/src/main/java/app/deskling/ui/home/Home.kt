package app.deskling.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import app.deskling.container
import app.deskling.domain.Book
import app.deskling.domain.Level
import app.deskling.domain.Member
import app.deskling.domain.Quests
import app.deskling.domain.Say
import app.deskling.domain.count
import app.deskling.domain.fmt
import app.deskling.domain.minsShort
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Ico
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Office
import app.deskling.ui.art.Pic
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Slip
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/** One screen: the brass plate on the door, the office with its staff and someone's word, today's memo pad with three stamps. */
@Composable
fun HomeScreen(b: Book, nav: Nav) {
    var sheet by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Plate(b, nav)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Office(b, Modifier.fillMaxSize(), onMember = { nav.push(Screen.MemberPage(it.key)) }, onEgg = { nav.push(Screen.MemberPage(it.key)) },
                onPile = { nav.tab = 1; nav.list = "today" })
            Bubble(b, nav, Modifier.align(Alignment.TopCenter).padding(top = 6.dp, start = 26.dp, end = 26.dp))
        }
        Pad(b, nav) { sheet = "quests" }
    }
    if (sheet == "quests") QuestsSheet(b) { sheet = null }
}

/** The brass plate on the office door: its rank, the staff; paperclips and the workday streak typed beside it. */
@Composable
private fun Plate(b: Book, nav: Nav) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(Brush.verticalGradient(listOf(Color(0xFFE9CF8E), Color(0xFFC79E4E))))
            .border(1.5.dp, Color(0xFF8A6A2A), RoundedCornerShape(4.dp)).tap { nav.tab = 3 }.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // two screws
                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF8A6A2A)))
                Text(Level.title(b.level).uppercase(), style = T.mono.copy(color = Color(0xFF3A2A10), fontSize = 14.sp, letterSpacing = 2.sp), modifier = Modifier.weight(1f).padding(horizontal = 6.dp), maxLines = 1)
                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF8A6A2A)))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                Text(tr("разряд ${b.level} · штат ${b.staff.count { it.hatched }}", "grade ${b.level} · staff ${b.staff.count { it.hatched }}"), style = T.tiny.copy(color = Color(0xFF5A4318)))
                Strip(Level.progress(b.totalXp), Color(0xFF5A4318), Modifier.padding(start = 8.dp).weight(1f))
            }
        }
        Column(Modifier.padding(start = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Pic("ic_clip", 18.dp); Text(fmt(b.clips), style = T.mono.copy(color = C.ink, fontSize = 13.sp)) }
            Row(verticalAlignment = Alignment.CenterVertically) { Pic("stamp_12", 18.dp, grey = b.streak == 0); Text(" ${b.streak}", style = T.mono.copy(color = C.ink, fontSize = 13.sp)) }
        }
        Box(Modifier.size(40.dp).clip(CircleShape).tap { nav.push(Screen.Settings) }, contentAlignment = Alignment.Center) { Icon(Icons.GEAR, C.mute, 22.dp) }
    }
}

/** Who speaks now and what they say; a tap goes where it points. */
private class Word(val who: Member, val text: String, val go: () -> Unit)

@Composable
private fun Bubble(b: Book, nav: Nav, modifier: Modifier) {
    val w = word(b, nav) ?: return
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(C.card.copy(alpha = .94f)).border(1.5.dp, C.frame, RoundedCornerShape(16.dp)).tap(w.go)
        .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Mini(w.who.kind.id, 30.dp)
        Text(Say.g(w.text), style = T.handS.copy(textAlign = TextAlign.Start), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
    }
}

private fun word(b: Book, nav: Nav): Word? {
    fun post(id: String) = b.posts.first { it.kind.id == id }
    val sec = post("secretary")
    val sh = b.sheet(b.today)
    val back = b.open.filter { b.returned(it) }
    return when {
        b.night && post("watchman").hatched -> Word(post("watchman"), tr("Контора закрыта. Дела подождут до утра.", "The office is closed. The work can wait till morning.")) { nav.tab = 2; nav.tool = 2 }
        b.night -> Word(sec, tr("Рабочий день окончен. До завтра!", "The working day is over. See you tomorrow!")) { nav.tab = 2; nav.tool = 2 }
        back.isNotEmpty() && post("archivist").hatched -> Word(post("archivist"), tr("Принёс из-под сукна: «${back[0].title}»", "Brought back from the shelf: «${back[0].title}»")) { nav.push(Screen.TaskEdit(back[0].id)) }
        b.inbox.isNotEmpty() && b.briefDue -> Word(sec, tr("Доброе утро! Во входящих ${b.inbox.size}. Летучка?", "Good morning! ${b.inbox.size} in the inbox. Briefing?")) { nav.push(Screen.Briefing) }
        b.briefDue -> Word(sec, tr("Доброе утро! Начнём с летучки?", "Good morning! Start with the briefing?")) { nav.push(Screen.Briefing) }
        !sh.fits && sh.planned > 0 -> Word(if (post("clockmaker").hatched) post("clockmaker") else sec,
            tr("Сегодня не влезает: план ${minsShort(sh.planned)}, свободно ${minsShort(maxOf(0, sh.left))}", "Today doesn't fit: ${minsShort(sh.planned)} planned, ${minsShort(maxOf(0, sh.left))} free")) { nav.tab = 2; nav.tool = 2 }
        b.frog?.open == true -> Word(sec, tr("Лягушка дня: «${b.frog.title}». Съешь её первой!", "Frog of the day: «${b.frog.title}». Eat it first!")) { nav.push(Screen.TaskEdit(b.frog.id)) }
        b.reviewDue && post("accountant").hatched -> Word(post("accountant"), tr("Пятница! Сведём итоги недели?", "It's Friday! Shall we balance the week?")) { nav.push(Screen.Review) }
        b.reviewDue -> Word(sec, tr("Пятница! Пора на планёрку – подведём итоги недели.", "Friday! Time for the review – let's sum up the week.")) { nav.push(Screen.Review) }
        b.inbox.isNotEmpty() -> Word(sec, tr("Во входящих ${b.inbox.size}. Разберём?", "${b.inbox.size} in the inbox. Sort them?")) { nav.push(Screen.Briefing) }
        b.todayList.isEmpty() && b.doneToday.isNotEmpty() -> Word(sec, tr("На сегодня всё сделано. Можно выдохнуть!", "All done for today. You can breathe out!")) { nav.share = true }
        b.todayList.isEmpty() -> Word(sec, tr("На сегодня ничего. Скажи, что записать!", "Nothing for today. Tell me what to write down!")) { nav.capture = "" }
        else -> b.todayList.first().let { t -> Word(sec, tr("Дальше по плану: «${t.title}»", "Next on the plan: «${t.title}»")) { nav.push(Screen.TaskEdit(t.id)) } }
    }
}

/**
 * Today as a memo pad on the desk: a spiral binding, ruled lines, the first three tasks written in, a box to tick each;
 * along the bottom three rubber stamps – the briefing, the tasks of the day, the shop.
 */
@Composable
private fun Pad(b: Book, nav: Nav, onQuests: () -> Unit) {
    val c = androidx.compose.ui.platform.LocalContext.current.container
    val sh = b.sheet(b.today)
    val list = b.todayList
    val rule = C.blue.copy(alpha = .18f); val margin = C.stamp.copy(alpha = .35f); val ring = C.mute
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).shadow(3.dp).background(C.card).drawBehind {
        // the spiral binding along the top and the red margin
        var x = 14.dp.toPx(); while (x < size.width - 8.dp.toPx()) { drawCircle(ring, 3.dp.toPx(), Offset(x, 0f), style = Stroke(1.5.dp.toPx())); x += 18.dp.toPx() }
        drawLine(margin, Offset(34.dp.toPx(), 0f), Offset(34.dp.toPx(), size.height), 1.dp.toPx())
        var y = 34.dp.toPx(); while (y < size.height - 40.dp.toPx()) { drawLine(rule, Offset(0f, y), Offset(size.width, y), 1f); y += 28.dp.toPx() }
    }.padding(top = 8.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().tap { nav.tab = 1; nav.list = "today" }.padding(start = 40.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("На сегодня", "For today"), style = T.hand)
            Text("  " + if (list.isEmpty()) "" else count(list.size, "дело", "дела", "дел", "task", "tasks"), style = T.handS.copy(color = C.mute), modifier = Modifier.weight(1f))
            Pic("prop_candle", 18.dp, grey = sh.planned == 0)
            Text(if (sh.planned == 0) "–" else "${minsShort(sh.planned)}/${minsShort(maxOf(0, sh.left))}", style = T.mono.copy(color = if (sh.fits) C.ok else C.bad))
        }
        if (list.isEmpty()) Text(tr("пусто – запиши, что сделать", "empty – jot down what to do"), style = T.handS.copy(color = C.mute), modifier = Modifier.height(28.dp).padding(start = 40.dp).tap { nav.capture = "" })
        list.take(3).forEach { t ->
            Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp, 28.dp).tap { c.write { complete(t); say(tr("Исполнено: ", "Done: ") + t.title) } }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(15.dp).border(1.5.dp, C.ink.copy(alpha = .6f), RoundedCornerShape(2.dp)))
                }
                Text((if (t.frog == b.today) "🐸 " else "") + t.title, style = T.handS.copy(color = if (b.overdue(t)) C.bad else C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 6.dp).tap { nav.push(Screen.TaskEdit(t.id)) })
                if (t.time >= 0) Text(app.deskling.domain.hm(t.time), style = T.mono, modifier = Modifier.padding(end = 10.dp))
            }
        }
        if (list.size > 3) Text(tr("и ещё ${list.size - 3}…", "and ${list.size - 3} more…"), style = T.handS.copy(color = C.mute), modifier = Modifier.padding(start = 40.dp).tap { nav.tab = 1; nav.list = "today" })
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StampBtn("bell", tr("Летучка", "Briefing"), C.acc, Modifier.weight(1f), if (b.briefDue || b.inbox.isNotEmpty()) maxOf(1, b.inbox.size) else 0) { nav.push(Screen.Briefing) }
            StampBtn("scroll", tr("Задания", "Tasks"), C.stamp, Modifier.weight(1f), Quests.waiting(b), onQuests)
            StampBtn("chest", tr("Лавка", "Shop"), C.blue, Modifier.weight(1f)) { nav.push(Screen.Shop) }
        }
    }
}

/** A rubber-stamp impression: a double ink frame, a pixel thing and a word; a red dot when something waits. */
@Composable
private fun StampBtn(icon: String, label: String, ink: Color, modifier: Modifier, dot: Int = 0, onClick: () -> Unit) {
    Box(modifier) {
        Row(Modifier.fillMaxWidth().rotate(-1.5f).border(1.5.dp, ink.copy(alpha = .8f), RoundedCornerShape(3.dp)).padding(2.dp).border(.8.dp, ink.copy(alpha = .5f), RoundedCornerShape(2.dp))
            .tap(onClick).padding(horizontal = 6.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Ico(icon, 24.dp)
            Text(label.uppercase(), style = T.mono.copy(color = ink, fontSize = 11.sp, letterSpacing = 1.sp), modifier = Modifier.padding(start = 4.dp), maxLines = 1)
        }
        if (dot > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-6).dp).size(17.dp).clip(CircleShape).background(C.stamp), contentAlignment = Alignment.Center) {
            Text("${minOf(dot, 9)}", style = T.tiny.copy(color = Color.White, fontSize = 9.sp))
        }
    }
}

/** A thin strip of colour to mark a level of something. */
@Composable
fun Strip(f: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(C.track)) {
        Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(50)).background(color))
    }
}

