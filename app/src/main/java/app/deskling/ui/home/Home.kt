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

/** One screen: the office with its staff, someone's word, today's top slips, three doors. */
@Composable
fun HomeScreen(b: Book, nav: Nav) {
    var sheet by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Hud(b, nav)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Office(b, Modifier.fillMaxSize(), onMember = { nav.push(Screen.MemberPage(it.key)) }, onEgg = { nav.push(Screen.MemberPage(it.key)) },
                onPile = { nav.tab = 1; nav.list = "today" })
            Bubble(b, nav, Modifier.align(Alignment.TopCenter).padding(top = 6.dp, start = 26.dp, end = 26.dp))
        }
        Today(b, nav)
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Door("bell", tr("Летучка", "Briefing"), Modifier.weight(1f), dot = if (b.briefDue || b.inbox.isNotEmpty()) maxOf(1, b.inbox.size) else 0) { nav.push(Screen.Briefing) }
            Door("scroll", tr("Задания", "Tasks"), Modifier.weight(1f), dot = Quests.waiting(b)) { sheet = "quests" }
            Door("chest", tr("Лавка", "Shop"), Modifier.weight(1f)) { nav.push(Screen.Shop) }
        }
    }
    if (sheet == "quests") QuestsSheet(b) { sheet = null }
}

/** The top line: the office's level ring and name, paperclips, the workday streak, the settings. */
@Composable
private fun Hud(b: Book, nav: Nav) {
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            val p = Level.progress(b.totalXp); val acc = C.acc; val track = C.track
            Canvas(Modifier.fillMaxSize()) {
                drawArc(track, -90f, 360f, false, style = Stroke(4.dp.toPx()))
                drawArc(acc, -90f, 360f * p, false, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            }
            Text("${b.level}", style = T.numS)
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(Level.title(b.level), style = T.h3.copy(fontFamily = app.deskling.ui.theme.Serif), maxLines = 1)
            Text(tr("уровень ${b.level} · штат ${b.staff.count { it.hatched }}", "level ${b.level} · staff ${b.staff.count { it.hatched }}"), style = T.tiny)
        }
        Chip2("ic_clip", fmt(b.clips))
        Spacer(Modifier.width(6.dp))
        Chip2("stamp_12", "${b.streak}", dim = b.streak == 0)
        Box(Modifier.size(42.dp).clip(CircleShape).tap { nav.push(Screen.Settings) }, contentAlignment = Alignment.Center) { Icon(Icons.GEAR, C.mute, 22.dp) }
    }
}

@Composable
private fun Chip2(icon: String, text: String, dim: Boolean = false) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(C.card).border(1.dp, C.line, RoundedCornerShape(50)).padding(start = 4.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Pic(icon, 24.dp, grey = dim)
        Text(text, style = T.smallB, modifier = Modifier.padding(start = 2.dp))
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
 * Today on a strip of cork: how many tasks and whether they fit, and the first two slips.
 * The rest lives in «Дела».
 */
@Composable
private fun Today(b: Book, nav: Nav) {
    val sh = b.sheet(b.today)
    val list = b.todayList
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().tap { nav.tab = 1; nav.list = "today" }.padding(top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Сегодня", "Today"), style = T.h3.copy(fontFamily = app.deskling.ui.theme.Serif))
            Text("  " + if (list.isEmpty() && b.doneToday.isEmpty()) tr("пусто", "empty") else count(list.size, "дело", "дела", "дел", "task", "tasks") +
                tr(" · сделано ${b.doneToday.size}", " · ${b.doneToday.size} done"), style = T.small, modifier = Modifier.weight(1f), maxLines = 1)
            // the Clockmaker's verdict as a small candle: lit = fits, red = doesn't
            Pic("prop_candle", 20.dp, grey = sh.planned == 0)
            Text(if (sh.planned == 0) "–" else "${minsShort(sh.planned)}/${minsShort(maxOf(0, sh.left))}", style = T.mono.copy(color = if (sh.fits) C.ok else C.bad))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (list.isEmpty()) Row(Modifier.fillMaxWidth().height(46.dp).card().tap { nav.capture = "" }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.PLUS, C.mute, 18.dp)
                Text(tr("Записать дело – Тесёмка всё поймёт", "Jot down a task – Tassel will understand"), style = T.small, modifier = Modifier.padding(start = 8.dp))
            }
            list.take(2).forEach { t -> Slip(b, t, compact = true) { nav.push(Screen.TaskEdit(t.id)) } }
        }
    }
}

/** A door at the bottom: a pixel thing and a word, a red dot when something waits. */
@Composable
private fun Door(icon: String, label: String, modifier: Modifier, dot: Int = 0, onClick: () -> Unit) {
    Box(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 3.dp).card().tap(onClick).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Ico(icon, 28.dp)
            Text(label, style = T.smallB, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
        }
        if (dot > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp).size(18.dp).clip(CircleShape).background(C.stamp), contentAlignment = Alignment.Center) {
            Text("${minOf(dot, 9)}", style = T.tiny.copy(color = Color.White))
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

