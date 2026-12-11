package app.deskling.ui.staff

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.container
import app.deskling.domain.Book
import app.deskling.domain.Decors
import app.deskling.domain.Grow
import app.deskling.domain.Member
import app.deskling.domain.Stamps
import app.deskling.domain.count
import app.deskling.domain.dayShort
import app.deskling.domain.fmt
import app.deskling.domain.fmtDayShort
import app.deskling.domain.mins
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Glow
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Pic
import app.deskling.ui.art.eggOf
import app.deskling.ui.art.frameOf
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Page
import app.deskling.ui.components.Popup
import app.deskling.ui.components.Section
import app.deskling.ui.components.Segments
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.home.Strip
import app.deskling.ui.theme.C
import app.deskling.ui.theme.Serif
import app.deskling.ui.theme.T
import java.time.LocalDate

/** «Штат»: the staff in their frames, the stamp book, the office's report. */
@Composable
fun StaffPage(b: Book, nav: Nav) {
    var tab by rememberSaveable { mutableStateOf(0) }
    androidx.activity.compose.BackHandler { nav.pop() }
    Column(Modifier.fillMaxSize().background(C.bg).tap {}.statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).tap { nav.pop() }, contentAlignment = Alignment.Center) { app.deskling.ui.components.Icon(app.deskling.ui.components.Icons.BACK, C.ink, 22.dp) }
            Text(tr("Штат", "Staff"), style = T.h2)
        }
        Segments(listOf(tr("Сотрудники", "People"), tr("Печати", "Stamps"), tr("Отчёт", "Report")), tab, Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) { tab = it }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            when (tab) {
                0 -> People(b, nav)
                1 -> StampBook(b)
                else -> Report(b, nav)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun People(b: Book, nav: Nav) {
    Text(tr("ДОЛЖНОСТИ", "POSTS"), style = T.sec, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
    Grid(b.posts, b, nav)
    Text(tr("ДЕЛОПРОИЗВОДИТЕЛИ", "CLERKS"), style = T.sec, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
    if (b.clerks.isEmpty()) Text(tr("У каждой папки-проекта свой делопроизводитель. Заведи папку во вкладке «Дела» или напиши «#Название» в строке записи.",
        "Every project folder has its own clerk. Make a folder in «Tasks» or write «#Name» when jotting down."), style = T.small)
    else Grid(b.clerks.sortedBy { if (it.folder?.closed == 0L) 0 else 1 }, b, nav)
    Text(tr("Ещё ${b.folders.size.let { 18 - minOf(18, b.clerks.map { it.kind.id }.distinct().size) }} видов делопроизводителей ждут своих папок.",
        "${18 - minOf(18, b.clerks.map { it.kind.id }.distinct().size)} more kinds of clerks are waiting for their folders."), style = T.tiny, modifier = Modifier.padding(top = 10.dp))
}

/** Portraits in gilt-edged frames, three in a row; an egg where the post is still vacant. */
@Composable
private fun Grid(list: List<Member>, b: Book, nav: Nav) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { m ->
                    Column(Modifier.weight(1f).card(color = if (m.hatched) C.card else C.card2).tap { nav.push(Screen.MemberPage(m.key)) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF000000 or m.kind.color).copy(alpha = .14f)), contentAlignment = Alignment.BottomCenter) {
                            if (m.stage >= Grow.GLOW) Glow(86.dp)
                            if (m.hatched) Creature(m.kind.id, frameOf(m.stage), 82.dp, shiny = m.shiny) else Pic(eggOf(m.kind.id), 50.dp, Modifier.padding(bottom = 12.dp))
                        }
                        Text(m.name, style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                        Text(if (m.post) m.kind.title else m.folder?.title ?: "", style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (m.hatched) Grow.name(m.stage) else tr("вакансия", "vacancy"), style = T.tiny.copy(color = if (m.hatched) C.acc else C.mute, fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (m.hatched) Strip(m.progress, C.gold, Modifier.padding(top = 3.dp))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The stamp book: one line per ladder, its stamp inked when earned, the tiers as small dots, how far to the next. */
@Composable
private fun StampBook(b: Book) {
    val next = Stamps.next(b).associateBy { it.first.id }
    Text(tr("Печатей: ${b.stamps.size} из ${Stamps.all.size}", "Stamps: ${b.stamps.size} of ${Stamps.all.size}"), style = T.small, modifier = Modifier.padding(bottom = 8.dp))
    Column(Modifier.fillMaxWidth().card(color = Color(0xFFF8F1DF)).drawBehind {
        var y = 52.dp.toPx(); while (y < size.height) { drawLine(Color(0x22406080), Offset(0f, y), Offset(size.width, y), 1f); y += 76.dp.toPx() }
    }.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Stamps.ladders.forEach { l ->
            val got = b.stamps.filter { it.ladder.id == l.id }
            val n = next[l.id]
            Row(Modifier.fillMaxWidth().height(76.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) { Pic("stamp_${l.pic}", 58.dp, alpha = if (got.isEmpty()) .25f else 1f, grey = got.isEmpty()) }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(l.title + if (got.isNotEmpty()) " " + listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII")[got.size - 1] else "", style = T.bodyB.copy(color = Color(0xFF2B2418), fontFamily = Serif))
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        l.goals.indices.forEach { i -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (i < got.size) C.stamp else Color(0x33000000))) }
                    }
                    Text(if (n != null) tr("следующая: ", "next: ") + l.what(n.second) else tr("все печати собраны", "all stamps collected"), style = T.tiny.copy(color = Color(0xFF7A6A52)))
                }
            }
        }
    }
}

/**
 * The report as a page of the Accountant's ledger: this week against the last, twelve weeks of work as a row of stamped columns,
 * the folders' share this month, and the month's honest days. «Поделиться» makes a card of it.
 */
@Composable
private fun Report(b: Book, nav: Nav) {
    val w0 = b.week; val w1 = w0 - 7
    val now = b.doneIn(w0, w0 + 6); val last = b.doneIn(w1, w1 + 6)
    fun frogs(l: List<app.deskling.data.Task>) = l.count { b.frogEaten(it) }
    fun honest(from: Long, to: Long) = b.honest.count { it in from..to }
    fun time(l: List<app.deskling.data.Task>) = l.sumOf { b.est(it) }
    val acc = b.posts.first { it.kind.id == "accountant" }
    Row(verticalAlignment = Alignment.Bottom) {
        if (acc.hatched) Creature("accountant", 3, 78.dp) else Pic(eggOf("accountant"), 44.dp)
        Text(if (acc.hatched) tr("${acc.name} свёл итоги недели", "${acc.name} has balanced the week") else tr("Счетовод вылупится на первой пятничной планёрке", "The Accountant hatches at the first Friday review"),
            style = T.handS, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
    }
    Column(Modifier.fillMaxWidth().card(color = Color(0xFFF8F1DF)).padding(12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("", Modifier.weight(1.6f)); Text(tr("эта", "this"), style = T.mono, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(tr("прошлая", "last"), style = T.mono, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        listOf(
            tr("Сделано дел", "Tasks done") to (fmt(now.size) to fmt(last.size)),
            tr("Часов работы", "Hours of work") to (app.deskling.domain.fmt1(time(now) / 60.0) to app.deskling.domain.fmt1(time(last) / 60.0)),
            tr("Трудных – первыми", "Hardest first") to (fmt(frogs(now)) to fmt(frogs(last))),
            tr("Честных дней", "Honest days") to (fmt(honest(w0, w0 + 6)) to fmt(honest(w1, w1 + 6))),
            tr("Домой вовремя", "Home on time") to (fmt(b.onTime.count { it >= w0 }) to fmt(b.onTime.count { it in w1 until w0 })),
            tr("Хвостов сейчас", "Overdue now") to (fmt(b.overdueList.size) to "–"),
        ).forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).drawBehind { drawLine(Color(0x33406080), Offset(0f, size.height + 5.dp.toPx()), Offset(size.width, size.height + 5.dp.toPx()), 1f) }) {
                Text(k, style = T.body.copy(color = Color(0xFF2B2418), fontFamily = Serif), modifier = Modifier.weight(1.6f))
                Text(v.first, style = T.bodyB.copy(color = Color(0xFF2B2418)), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text(v.second, style = T.body.copy(color = Color(0xFF7A6A52)), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
    }
    Section(tr("12 недель", "12 weeks"))
    val weeks = (11 downTo 0).map { w0 - it * 7L }
    val vals = weeks.map { b.doneIn(it, it + 6).size }
    val max = maxOf(1, vals.maxOrNull() ?: 1)
    Row(Modifier.fillMaxWidth().height(120.dp).card().padding(10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        weeks.forEachIndexed { i, w ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (vals[i] > 0) Text("${vals[i]}", style = T.tiny.copy(fontSize = 9.sp))
                Box(Modifier.fillMaxWidth().height((70f * vals[i] / max).coerceAtLeast(2f).dp).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    .background(if (w == w0) C.stamp else C.acc.copy(alpha = .6f)))
                Text(fmtDayShort(w).substringBefore(' '), style = T.tiny.copy(fontSize = 8.sp), maxLines = 1)
            }
        }
    }
    val month = LocalDate.ofEpochDay(b.today).withDayOfMonth(1).toEpochDay()
    val inMonth = b.doneIn(month, b.today)
    if (inMonth.isNotEmpty()) {
        Section(tr("Папки за месяц", "Folders this month"))
        inMonth.groupBy { it.folderId }.entries.sortedByDescending { it.value.size }.take(6).forEach { (fid, l) ->
            val f = b.folderById[fid]
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (f != null) Mini(f.species, 28.dp, shiny = f.shiny) else Mini("secretary", 28.dp, shiny = "secretary" in b.s.shiny)
                Text(f?.title ?: tr("Без папки", "No folder"), style = T.smallB, modifier = Modifier.padding(start = 6.dp).width(110.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Strip(l.size.toFloat() / inMonth.size, f?.let { Color(0xFF000000 or it.color) } ?: C.mute, Modifier.weight(1f))
                Text("  ${l.size}", style = T.smallB)
            }
        }
    }
    Section(tr("Неделя по дням", "The week by day"))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (0..6).forEach { i ->
            val d = w0 + i; val n = b.doneByDay[d]?.size ?: 0
            Column(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(if (d in b.honest) C.okSoft else C.card2).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(dayShort(i), style = T.tiny)
                Text(if (d > b.today) "" else "$n", style = T.bodyB)
                if (d in b.honest) Pic("stamp_2", 16.dp)
            }
        }
    }
    Text(tr("Зелёным – честные дни: план влез в свободные часы и выполнен.", "Green: honest days – the plan fit the free hours and got done."), style = T.tiny, modifier = Modifier.padding(top = 6.dp))
    Spacer(Modifier.height(12.dp))
    Btn(tr("Поделиться отчётом", "Share the report"), Modifier.fillMaxWidth()) { nav.share = true }
    Text(tr("Всего сделано: ${count(b.done.size, "дело", "дела", "дел", "task", "tasks")}, ${mins(b.done.sumOf { b.est(it) })} работы.",
        "Done in all: ${count(b.done.size, "дело", "дела", "дел", "task", "tasks")}, ${mins(b.done.sumOf { b.est(it) })} of work."), style = T.tiny, modifier = Modifier.padding(top = 8.dp))
}

// ---------------- one member of staff ----------------

/** A member's file: the portrait, the name (renameable), the rank and how far to the next, what they do and how they grow. */
@Composable
fun MemberPage(key: String, b: Book, nav: Nav) {
    val c = LocalContext.current.container
    val m = b.member(key) ?: run { nav.pop(); return }
    var rename by remember { mutableStateOf(false) }
    var frame by remember { mutableStateOf(-1) }
    Page(m.name, { nav.pop() }) {
        Box(Modifier.fillMaxWidth().height(220.dp).card(color = Color(0xFF000000 or m.kind.color).copy(alpha = .12f)), contentAlignment = Alignment.BottomCenter) {
            if (m.stage >= Grow.GLOW) Glow(210.dp)
            if (m.hatched) Creature(m.kind.id, if (frame >= 0) frame else frameOf(m.stage, b.mood(m)), 200.dp, shiny = m.shiny)
            else Pic(eggOf(m.kind.id), 110.dp, Modifier.padding(bottom = 40.dp))
        }
        if (m.hatched) Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (0..5).forEach { f ->
                Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(6.dp)).background(if (f == frame) C.accSoft else C.card2).tap { frame = if (frame == f) -1 else f }, contentAlignment = Alignment.Center) {
                    Mini(m.kind.id, 40.dp, frame = f, shiny = m.shiny)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.name, style = T.title)
                Text((if (m.post) m.kind.title else tr("Делопроизводитель · ", "Clerk · ") + m.kind.title) + (m.folder?.let { " · «${it.title}»" } ?: ""), style = T.small)
                if (m.shiny) Text(tr("✦ Редкий окрас", "✦ Rare colours"), style = T.smallB.copy(color = C.gold))
            }
            Ghost(tr("Имя", "Name"), small = true) { rename = true }
        }
        if (m.hatched) {
            Text(Grow.name(m.stage), style = T.h3.copy(color = C.acc), modifier = Modifier.padding(top = 10.dp))
            Strip(m.progress, C.gold, Modifier.padding(top = 4.dp))
            Text(if (m.stage >= Grow.TOP) tr("Выше только звёзды.", "Only the stars are higher.")
                else tr("Опыт ${fmt(m.xp)} · до звания «${Grow.name(m.stage + 1)}» ещё ${fmt(Grow.steps[m.stage + 1] - m.xp)}", "Experience ${fmt(m.xp)} · ${fmt(Grow.steps[m.stage + 1] - m.xp)} to «${Grow.name(m.stage + 1)}»"),
                style = T.tiny, modifier = Modifier.padding(top = 3.dp))
        } else Text(tr("Вакансия ещё открыта.", "The post is still vacant."), style = T.h3.copy(color = C.mute), modifier = Modifier.padding(top = 10.dp))
        Section(tr("Чем занят", "What they do"))
        Text(m.kind.about, style = T.body)
        Section(tr("Как растёт", "How they grow"))
        Text(m.kind.grows, style = T.body)
        if (m.folder != null) Ghost(tr("Открыть папку", "Open the folder"), Modifier.fillMaxWidth().padding(top = 12.dp), small = true) { nav.push(Screen.FolderPage(m.folder.id)) }
        Section(tr("Звания", "Ranks"))
        (0..Grow.TOP).forEach { st ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (m.stage >= st) C.gold else C.track))
                Text(Grow.name(st), style = (if (m.stage == st) T.smallB else T.small).copy(color = if (m.stage >= st) C.ink else C.mute), modifier = Modifier.padding(start = 8.dp).weight(1f))
                Text(fmt(Grow.steps[st]), style = T.mono)
            }
        }
        if (m.hatched && !m.shiny) {
            Section(tr("Чернила блеска", "Shine ink"))
            Text(tr("Перекрашивают сотрудника в редкие цвета. Навсегда.", "Recolour a member of staff in rare colours. For good."), style = T.small)
            Btn(tr("Перекрасить за ${Decors.SHINY} скрепок", "Recolour for ${Decors.SHINY} paperclips"), Modifier.fillMaxWidth().padding(top = 8.dp), enabled = b.clips >= Decors.SHINY) {
                c.write { if (shine(m.key)) say(tr("${m.name} сияет!", "${m.name} shines!")) }
            }
        }
    }
    if (rename) {
        var name by remember { mutableStateOf(m.name) }
        Popup({ rename = false }) {
            Text(tr("Как зовут?", "What's their name?"), style = T.h2)
            Field(name, { name = it }, m.kind.defaultName, Modifier.fillMaxWidth().padding(top = 10.dp), autoFocus = true)
            Spacer(Modifier.height(12.dp))
            Btn(tr("Готово", "Done"), Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                rename = false
                val n = name.trim()
                c.write {
                    if (m.folder != null) saveFolder(m.folder.copy(name = n))
                    else settings.update { it.copy(names = it.names + (m.kind.id to n)) }
                }
            }
        }
    }
}

