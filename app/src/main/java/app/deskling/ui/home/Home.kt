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
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Slip
import app.deskling.ui.tasks.DayDots
import app.deskling.ui.tasks.NowCard
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/** One screen: the brass plate on the door, the office with its staff and someone's word, today's memo pad with three stamps. */
@Composable
fun HomeScreen(b: Book, nav: Nav) {
    var sheet by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Plate(b, nav) { sheet = "quests" }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Office(b, Modifier.fillMaxSize(), onMember = { nav.push(Screen.MemberPage(it.key)) }, onEgg = { nav.push(Screen.MemberPage(it.key)) },
                onPile = { nav.tab = 1; nav.list = "today" })
            Bubble(b, nav, Modifier.align(Alignment.TopCenter).padding(top = 6.dp, start = 26.dp, end = 26.dp))
        }
        Pad(b, nav)
    }
    if (sheet == "quests") QuestsSheet(b) { sheet = null }
}

/** The top line: the office's name and grade, paperclips, the settings. Nothing more. */
@Composable
private fun Plate(b: Book, nav: Nav, onQuests: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).tap { nav.tab = 3 }) {
            Text(Level.title(b.level), style = T.title.copy(fontSize = 22.sp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("разряд ${b.level} · ", "grade ${b.level} · "), style = T.small)
                Pic("ic_clip", 14.dp); Text(fmt(b.clips), style = T.small)
            }
        }
        Door("bell", if (b.briefDue || b.inbox.isNotEmpty()) maxOf(1, b.inbox.size) else 0) { nav.push(Screen.Briefing) }
        Door("scroll", Quests.waiting(b), onQuests)
        Door("chest") { nav.push(Screen.Shop) }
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
        Mini(w.who.kind.id, 30.dp, shiny = w.who.shiny)
        Text(Say.g(w.text), style = T.handS.copy(textAlign = TextAlign.Start), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
    }
}

private fun word(b: Book, nav: Nav): Word? {
    fun post(id: String) = b.posts.first { it.kind.id == id }
    val sec = post("secretary")
    val sh = b.sheet(b.today)
    val back = b.open.filter { b.returned(it) }
    val morning = b.workday(b.today) && b.nowMin < b.r.open
    // the night guard grumbles at overtime (#28)
    val grumbles = listOf(
        tr("Опять засиделись. Мне-то положено не спать, а вам бы домой.", "Working late again. I'm paid to stay up – you should go home."),
        tr("Выходной же. Ну ладно, чайник поставлю.", "It's a day off. Oh well, I'll put the kettle on."),
        tr("Свет гасить или ещё посидим? Эх…", "Lights out, or are we staying? Sigh…"),
        tr("Работа не волк. А вы всё тут и тут.", "The work won't run off. And yet here you are."),
        tr("В моё время по ночам спали. Ну, кроме сторожей.", "In my day folk slept at night. Watchmen aside."),
    )
    return when {
        b.overtimeNow && post("nightguard").hatched -> Word(post("nightguard"), grumbles[(b.today % grumbles.size).toInt()]) { nav.tab = 1; nav.view = 4 }
        // before days off – «до понедельника», not «до утра» (#11); early on a working morning it is still «до утра»
        b.night && post("watchman").hatched -> Word(post("watchman"), if (morning || !b.restAhead) tr("Контора закрыта. Дела подождут до утра.", "The office is closed. The work can wait till morning.")
            else tr("Контора закрыта. Дела подождут ${b.tillNext}.", "The office is closed. The work can wait ${b.tillNext}.")) { nav.tab = 1; nav.view = 4 }
        b.night -> Word(sec, if (morning) tr("Ещё рано. Контора скоро откроется.", "It's early. The office opens soon.")
            else if (b.restAhead) tr("Рабочий день окончен. Хороших выходных – ${b.tillNext}!", "The working day is over. Have a good rest – see you ${b.tillNext.removePrefix("till ")}!")
            else tr("Рабочий день окончен. До завтра!", "The working day is over. See you tomorrow!")) { nav.tab = 1; nav.view = 4 }
        back.isNotEmpty() && post("archivist").hatched -> Word(post("archivist"), tr("Вернул отложенное: «${back[0].title}»", "Brought back from the shelf: «${back[0].title}»")) { nav.push(Screen.TaskEdit(back[0].id)) }
        b.inbox.isNotEmpty() && b.briefDue -> Word(sec, tr("Доброе утро! Во входящих ${b.inbox.size}. Летучка?", "Good morning! ${b.inbox.size} in the inbox. Briefing?")) { nav.push(Screen.Briefing) }
        b.briefDue -> Word(sec, tr("Доброе утро! Начнём с летучки?", "Good morning! Start with the briefing?")) { nav.push(Screen.Briefing) }
        !sh.fits && sh.planned > 0 -> Word(if (post("clockmaker").hatched) post("clockmaker") else sec,
            tr("Сегодня не влезает: план ${minsShort(sh.planned)}, свободно ${minsShort(maxOf(0, sh.left))}", "Today doesn't fit: ${minsShort(sh.planned)} planned, ${minsShort(maxOf(0, sh.left))} free")) { nav.tab = 1; nav.view = 4 }
        b.frog?.open == true -> Word(sec, tr("Трудное дело дня: «${b.frog.title}». Начни с него!", "Hardest task of the day: «${b.frog.title}». Start with it!")) { nav.push(Screen.TaskEdit(b.frog.id)) }
        b.reviewDue && post("accountant").hatched -> Word(post("accountant"), tr("Пятница! Сведём итоги недели?", "It's Friday! Shall we balance the week?")) { nav.push(Screen.Review) }
        b.reviewDue -> Word(sec, tr("Пятница! Пора на планёрку – подведём итоги недели.", "Friday! Time for the review – let's sum up the week.")) { nav.push(Screen.Review) }
        b.inbox.isNotEmpty() -> Word(sec, tr("Во входящих ${b.inbox.size}. Разберём?", "${b.inbox.size} in the inbox. Sort them?")) { nav.push(Screen.Briefing) }
        b.todayList.isEmpty() && b.doneToday.isNotEmpty() -> Word(sec, tr("На сегодня всё сделано. Можно выдохнуть!", "All done for today. You can breathe out!")) { nav.share = true }
        b.todayList.isEmpty() -> Word(sec, tr("На сегодня ничего. Скажи, что записать!", "Nothing for today. Tell me what to write down!")) { nav.capture = "" }
        else -> b.todayList.first().let { t -> Word(sec, tr("Дальше по плану: «${t.title}»", "Next on the plan: «${t.title}»")) { nav.push(Screen.TaskEdit(t.id)) } }
    }
}

/** Today: how much and whether it fits, the next two tasks, and three quiet doors – the briefing, the day's tasks, the shop. */
@Composable
private fun Pad(b: Book, nav: Nav) {
    val sh = b.sheet(b.today)
    val list = b.todayList
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
        Row(Modifier.fillMaxWidth().tap { nav.tab = 1; nav.list = "today" }, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Сегодня", "Today"), style = T.h3)
            DayDots(b, Modifier.weight(1f).padding(start = 10.dp))
            if (sh.planned > 0) Text(if (sh.fits) tr("влезает", "fits") else tr("не влезает", "won't fit"), style = T.smallB.copy(color = if (sh.fits) C.ok else C.bad), modifier = Modifier.padding(end = 10.dp))
            Btn(tr("+ Записать", "+ Jot down"), color = C.stamp, small = true) { nav.capture = "" }
        }
        Spacer(Modifier.height(6.dp))
        if (list.isEmpty()) Text(tr("Пусто. Нажми красную кнопку и запиши дело.", "Empty. Tap the red button to jot a task down."), style = T.small, modifier = Modifier.padding(vertical = 8.dp))
        list.firstOrNull()?.let { t -> NowCard(b, t) { nav.push(Screen.TaskEdit(t.id)) } }
        list.getOrNull(1)?.let { t ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).tap { nav.tab = 1; nav.list = "today" }, verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Потом: ", "Then: "), style = T.small)
                Text(t.title + if (t.time >= 0) " · " + app.deskling.domain.hm(t.time) else "", style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (list.size > 2) Text(tr("и ещё ${list.size - 2} ›", "and ${list.size - 2} more ›"), style = T.small)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** A quiet door: a pixel thing and a word, no frame; a red dot when something waits. */
@Composable
private fun Door(icon: String, dot: Int = 0, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).tap(onClick).padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Ico(icon, 30.dp)
            if (dot > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-3).dp).size(14.dp).clip(CircleShape).background(C.stamp), contentAlignment = Alignment.Center) {
                Text("${minOf(dot, 9)}", style = T.tiny.copy(color = Color.White, fontSize = 8.sp))
            }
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

