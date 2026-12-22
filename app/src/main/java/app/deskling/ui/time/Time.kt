package app.deskling.ui.time

import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.IntOffset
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.container
import app.deskling.data.Folder
import app.deskling.data.Spent
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Lang
import app.deskling.domain.dayShort
import app.deskling.domain.fmt
import app.deskling.domain.fmtDay
import app.deskling.domain.hm
import app.deskling.domain.tr
import app.deskling.domain.weekStart
import app.deskling.domain.weekday
import app.deskling.ui.Nav
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Mini
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Sheet
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.DatePick
import app.deskling.ui.tasks.DayTile
import app.deskling.ui.tasks.Pill
import app.deskling.ui.tasks.TimePick
import app.deskling.ui.tasks.TimeTile
import app.deskling.ui.theme.C
import app.deskling.ui.theme.Mono
import app.deskling.ui.theme.T
import kotlinx.coroutines.delay
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// ---------------- helpers ----------------

/** «18 ч 40 м», «45 м», «2 ч». */
fun hrs(m: Int): String { val h = m / 60; val r = m % 60
    return when { h == 0 -> tr("$r м", "${r}m"); r == 0 -> tr("$h ч", "${h}h"); else -> tr("$h ч $r м", "${h}h ${r}m") } }

/** A long total: from a hundred hours on the minutes are left out («157 ч», «1 240 ч»), so it fits the dial (#46). */
fun big(m: Int): String = if (m < 6_000) hrs(m) else fmt(m / 60) + tr(" ч", "h")

/** The running time as «1:05:23». */
fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "${s / 3600}:${(s / 60 % 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}" }

fun moneySign(b: Book) = b.s.money.ifBlank { if (Lang.ru) "₽" else "$" }
/** An amount with its sign the way the language writes it: «1 200 ₽», «$1,200». */
fun cash(b: Book, n: Int): String = moneySign(b).let { m -> if (Lang.ru || m == "₽" || m == "₸" || m == "₴") fmt(n) + " " + m else m + fmt(n) }
fun money(b: Book, minutes: Int, rate: Int): String? = if (rate <= 0 || minutes <= 0) null else cash(b, (minutes * rate + 30) / 60)

private val zone: ZoneId get() = ZoneId.systemDefault()
private fun minOfDay(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).let { it.hour * 60 + it.minute }
private fun msAt(day: Long, min: Int) = LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli() + min * 60_000L

/** The time now, ticking every second while shown (the demo's own «now» when it has one). */
@Composable
fun rememberNow(): Long {
    val c = LocalContext.current.container
    var n by remember { mutableLongStateOf(c.nowMs()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); n = c.nowMs() } }
    return n
}

fun folderTint(f: Folder?): Color = f?.let { Color(0xFF000000 or it.color) } ?: Color(0xFFB5413A)
/** The pet who keeps the time: the client's clerk, or the Clockmaker for work with no client. */
fun keeper(b: Book, folder: Long): String = b.folderById[folder]?.species ?: "clockmaker"
/** Whether that keeper wears the shine ink (#31). */
fun keeperShiny(b: Book, folder: Long): Boolean = b.folderById[folder]?.shiny ?: ("clockmaker" in b.s.shiny)

/** What a stretch of time was: the task's title, or the client's, or just «work». */
fun spentTitle(b: Book, sp: Spent): String = b.byId[sp.taskId]?.title ?: b.folderById[sp.folderId]?.title ?: tr("Просто работа", "Just work")

/** Stages to offer: the client's own first, then the usual ones. */
fun phaseChoices(b: Book, folder: Long): List<String> = (b.phases(folder) + b.phases(0) + listOf(
    tr("Созвон", "Call"), tr("Переписка", "Email"), tr("Работа", "Work"), tr("Правки", "Revisions"), tr("Документы", "Paperwork"))).distinct().take(9)

// ---------------- the bar on every tab ----------------

/** While the stopwatch runs: a slim card over the tabs with the pet at work, what is counted, the time, and «Стоп». */
@Composable
fun TimerBar(b: Book, nav: Nav, modifier: Modifier = Modifier) {
    val r = b.running ?: return
    val c = LocalContext.current.container
    val now = rememberNow()
    val tint = folderTint(b.folderById[r.folderId])
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp).shadow(3.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
        .background(C.card).tap { nav.tab = 2 }.padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) { Creature(keeper(b, r.folderId), 3, 40.dp, shiny = keeperShiny(b, r.folderId)) }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(spentTitle(b, r), style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(b.folderById[r.folderId]?.title?.takeIf { r.taskId > 0 }, r.phase.ifBlank { null }).joinToString(" · ").ifEmpty { tr("засекаю время", "timing it") },
                style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(clock(now - r.start), style = T.bodyB.copy(fontFamily = Mono, color = tint))
        Box(Modifier.padding(start = 8.dp).size(38.dp).clip(CircleShape).background(C.stamp).tap { c.write { stopTimer() } }, contentAlignment = Alignment.Center) {
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
        }
    }
}

// ---------------- the «Время» tab ----------------

/**
 * «Время» as a dial: the hours of a period around a clock face, each client a coloured arc with its pet sitting on it, the total in the middle.
 * On top – the stopwatch (or «Засечь» and the last jobs to carry on). A client's arc opens its stages, tasks and entries; the log is one tap away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeScreen(b: Book, nav: Nav) {
    val ctx = LocalContext.current
    val c0 = ctx.container
    var period by rememberSaveable { mutableStateOf(1) }
    // «Период» (#46): any month or year, paged by the arrows, or all the time there is
    var span by rememberSaveable { mutableStateOf(0) } // 0 a month, 1 a year, 2 everything
    var back by rememberSaveable { mutableStateOf(1) } // months back from this one
    val month0 = LocalDate.ofEpochDay(b.today).withDayOfMonth(1)
    val first = remember(b.spents) { b.spents.minOfOrNull { b.dayOfSpent(it) }?.let { LocalDate.ofEpochDay(it).withDayOfMonth(1) } ?: month0 }
    val most = (java.time.temporal.ChronoUnit.MONTHS.between(first, month0).toInt()).coerceAtLeast(0)
    val shown = month0.minusMonths(back.coerceIn(0, most).toLong())
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(nav.timePick) { if (nav.timePick) { start = true; nav.timePick = false } }
    var edit by remember { mutableStateOf<Spent?>(null) }
    var client by remember { mutableStateOf<Long?>(null) }
    var log by remember { mutableStateOf(false) }
    val (from, to) = when (period) {
        0 -> b.today to b.today
        1 -> weekStart(b.today) to weekStart(b.today) + 6
        2 -> LocalDate.ofEpochDay(b.today).withDayOfMonth(1).toEpochDay() to LocalDate.ofEpochDay(b.today).withDayOfMonth(1).plusMonths(1).minusDays(1).toEpochDay()
        else -> when (span) {
            0 -> shown.toEpochDay() to shown.plusMonths(1).minusDays(1).toEpochDay()
            1 -> LocalDate.of(shown.year, 1, 1).toEpochDay() to LocalDate.of(shown.year, 12, 31).toEpochDay()
            else -> 0L to Long.MAX_VALUE / 4
        }
    }
    val list = b.spentIn(from, to)
    val total = list.sumOf { b.mins(it) }
    val byClient = list.groupBy { it.folderId }.map { (f, l) -> f to l.sumOf { b.mins(it) } }.sortedByDescending { it.second }
    val earned = byClient.sumOf { (f, m) -> val rate = b.folderById[f]?.rate ?: 0; if (rate > 0) (m * rate + 30) / 60 else 0 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 20.dp)) {
        Text(tr("Время", "Time"), style = T.title)
        Box(Modifier.padding(top = 10.dp)) { Stopwatch(b, onStart = { start = true }) }
        // the period as four quiet words
        Row(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(50)).background(C.card2).padding(3.dp)) {
            listOf(tr("Сегодня", "Today"), tr("Неделя", "Week"), tr("Месяц", "Month"), tr("Период", "Period")).forEachIndexed { i, s ->
                Text(s, style = T.smallB.copy(color = if (i == period) C.ink else C.mute), textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (i == period) C.card else Color.Transparent).tap { period = i }.padding(vertical = 8.dp))
            }
        }
        if (period == 3) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // which month or year; the ends of the log are the ends of the way
            fun page(by: Int) { back = (back.coerceIn(0, most) + by).coerceIn(0, most) }
            val older = if (span == 0) back < most else span == 1 && shown.year > first.year
            val newer = if (span == 0) back > 0 && most > 0 else span == 1 && shown.year < month0.year
            val step = if (span == 0) 1 else 12
            Box(Modifier.size(40.dp).clip(CircleShape).then(if (older) Modifier.tap { page(step) } else Modifier), contentAlignment = Alignment.Center) { if (older) app.deskling.ui.components.Icon(app.deskling.ui.components.Icons.BACK, C.ink, 18.dp) }
            Text(when (span) { 0 -> app.deskling.domain.monthName(shown.monthValue).replaceFirstChar { it.uppercase() } + " ${shown.year}"; 1 -> tr("${shown.year} год", "${shown.year}"); else -> tr("За всё время", "All the time") },
                style = T.bodyB, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Box(Modifier.size(40.dp).clip(CircleShape).then(if (newer) Modifier.tap { page(-step) } else Modifier), contentAlignment = Alignment.Center) { if (newer) app.deskling.ui.components.Icon(app.deskling.ui.components.Icons.NEXT, C.ink, 18.dp) }
            listOf(tr("мес", "mo"), tr("год", "yr"), tr("всё", "all")).forEachIndexed { i, s ->
                Text(s, style = T.smallB.copy(color = if (i == span) C.acc else C.mute), modifier = Modifier.clip(RoundedCornerShape(50)).background(if (i == span) C.accSoft else Color.Transparent).tap { span = i }.padding(horizontal = 9.dp, vertical = 7.dp))
            }
        }
        Dial(b, byClient, total, earned, Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp)) { client = it }
        if (period == 3 && span < 2) Text(tr("За всё время: ", "All the time: ") + big(b.trackedMin), style = T.small, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        // the clients under the dial, as chips: pet, name, hours
        if (byClient.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            byClient.forEach { (f, m) ->
                val tint = folderTint(b.folderById[f])
                Row(Modifier.clip(RoundedCornerShape(50)).background(C.card).tap { client = f }.padding(start = 4.dp, end = 12.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(tint.copy(alpha = .18f)), contentAlignment = Alignment.BottomCenter) { Mini(keeper(b, f), 25.dp, shiny = keeperShiny(b, f)) }
                    Text(" " + (b.folderById[f]?.title ?: tr("без папки", "no folder")), style = T.smallB, maxLines = 1)
                    Text("  " + hrs(m), style = T.small.copy(color = tint))
                }
            }
        } else Text(tr("За этот срок ничего не засекали.", "Nothing timed in this period."), style = T.body.copy(color = C.mute), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        TagStats(b, list, from, to, total)
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Door("ic_ledger", tr("Журнал", "Log"), if (list.isNotEmpty()) "${list.size}" else null, Modifier.weight(1f)) { log = true }
            Door("ic_hourglass", tr("Добавить", "Add"), tr("вручную", "by hand"), Modifier.weight(1f)) { edit = Spent(start = msAt(b.today, 10 * 60), end = msAt(b.today, 11 * 60)) }
            Door("ic_scroll", tr("Таблица", "Table"), "CSV", Modifier.weight(1f)) { if (list.isNotEmpty()) shareCsv(ctx, b, list) else c0.say(tr("За этот срок нет записей", "No entries in this period")) }
        }
        // the last few entries, right here; the whole log is behind «Журнал»
        if (list.isNotEmpty()) {
            Text(tr("ПОСЛЕДНИЕ ЗАПИСИ", "LATEST ENTRIES"), style = T.sec, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { list.sortedByDescending { it.start }.take(3).forEach { sp -> LogRow(b, sp) { edit = sp } } }
        }
    }
    if (start) StartSheet(b, null) { start = false }
    client?.let { f -> ClientSheet(b, f, list.filter { it.folderId == f }, onEdit = { client = null; edit = it }) { client = null } }
    if (log) Sheet({ log = false }) {
        Text(tr("Журнал", "Log"), style = T.h2)
        if (period == 1 || period == 2 || (period == 3 && span == 0)) DayBars(b, list, from, to)
        LogList(b, list) { log = false; edit = it }
    }
    edit?.let { sp -> SpentSheet(b, sp) { edit = null } }
}

/**
 * The tags over the period: the hours on everything with a tag and the tasks with it done (a task has its own tags and its folder's).
 * A thing with two tags counts in both, so the rows may add up to more than the dial.
 */
@Composable
private fun TagStats(b: Book, list: List<Spent>, from: Long, to: Long, total: Int) {
    val doneIn = b.done.filter { it.doneDay in from..to }
    val tags = (b.allTags + b.folders.flatMap { it.tagList } + doneIn.flatMap { it.tagList }).distinctBy { it.lowercase() }
    if (tags.isEmpty()) return
    // time on a task counts for the task's tags (its own and its folder's); time with no task, for the folder's
    fun has(sp: Spent, t: String) = b.byId[sp.taskId]?.let { b.hasTag(it, t) } ?: (b.folderById[sp.folderId]?.tagList?.any { it.equals(t, true) } == true)
    val rows = tags.map { t -> Triple(t, list.filter { has(it, t) }.sumOf { b.mins(it) }, doneIn.count { b.hasTag(it, t) }) }
        .filter { it.second > 0 || it.third > 0 }.sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenByDescending { it.third })
    if (rows.isEmpty()) return
    Text(tr("ПО ТЕГАМ", "BY TAG"), style = T.sec, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
    rows.forEach { (t, m, n) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("#$t", style = T.small.copy(color = C.ink), modifier = Modifier.width(110.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(C.track)) {
                if (m > 0) Box(Modifier.fillMaxWidth((m.toFloat() / maxOf(1, total)).coerceIn(.03f, 1f)).height(10.dp).clip(RoundedCornerShape(50)).background(C.acc))
            }
            Column(Modifier.width(78.dp), horizontalAlignment = Alignment.End) {
                Text(if (m > 0) hrs(m) else "—", style = T.smallB)
                if (n > 0) Text(app.deskling.domain.count(n, "дело", "дела", "дел", "task done", "tasks done"), style = T.tiny)
            }
        }
    }
}

/** A button of the tab: a picture, a word, a small note. */
@Composable
private fun Door(pic: String, title: String, note: String?, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(C.card).tap(onClick).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        app.deskling.ui.art.Pic(pic, 32.dp)
        Text(title, style = T.smallB, modifier = Modifier.padding(top = 4.dp))
        if (note != null) Text(note, style = T.tiny)
    }
}

/** The clock face: a ring of the period's hours, an arc per client with the pet on it; the total and the money in the middle. */
@Composable
private fun Dial(b: Book, byClient: List<Pair<Long, Int>>, total: Int, earned: Int, modifier: Modifier = Modifier, onClient: (Long) -> Unit) {
    val track = C.track; val ring = 30.dp
    val arcs = remember(byClient, total) {
        var a = -90f
        byClient.map { (f, m) -> val sweep = 360f * m / maxOf(1, total); Triple(f, a, sweep).also { a += sweep } }
    }
    val tints = byClient.associate { (f, _) -> f to folderTint(b.folderById[f]) }
    Box(modifier.size(290.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(22.dp)) {
            val st = androidx.compose.ui.graphics.drawscope.Stroke(ring.toPx())
            drawCircle(track, size.minDimension / 2 - ring.toPx() / 2, style = st)
            // the hour marks inside
            val r = size.minDimension / 2 - ring.toPx() - 10.dp.toPx()
            for (i in 0 until 12) {
                val ang = Math.toRadians(i * 30.0 - 90)
                val o = Offset(center.x + (r * kotlin.math.cos(ang)).toFloat(), center.y + (r * kotlin.math.sin(ang)).toFloat())
                drawCircle(track, (if (i % 3 == 0) 3f else 1.6f).dp.toPx(), o)
            }
            val inset = ring.toPx() / 2
            arcs.forEach { (f, a, sw) ->
                val gap = if (arcs.size > 1) 1.5f else 0f
                drawArc(tints[f] ?: Color.Gray, a + gap, (sw - 2 * gap).coerceAtLeast(.5f), false, Offset(inset, inset),
                    androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset), style = st)
            }
        }
        // the pets sitting on their arcs
        val density = androidx.compose.ui.platform.LocalDensity.current
        val rr = with(density) { (145.dp - 22.dp - ring / 2).toPx() }
        arcs.filter { it.third >= 22f }.forEach { (f, a, sw) ->
            val ang = Math.toRadians((a + sw / 2).toDouble())
            val x = (rr * kotlin.math.cos(ang)).toFloat(); val y = (rr * kotlin.math.sin(ang)).toFloat()
            Box(Modifier.offset { IntOffset(x.toInt(), y.toInt()) }.size(42.dp).clip(CircleShape).background(C.card).border(2.dp, tints[f] ?: C.line, CircleShape).tap { onClient(f) },
                contentAlignment = Alignment.BottomCenter) { Mini(keeper(b, f), 38.dp, shiny = keeperShiny(b, f)) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(big(total), style = T.big.copy(fontSize = 32.sp, lineHeight = 36.sp))
            if (earned > 0) Text(cash(b, earned), style = T.h3.copy(color = C.ok))
            else Text(tr("учтено", "logged"), style = T.small)
        }
    }
}

/** A client opened: the pet, the hours and money, the stages as bars, the tasks, the entries. */
@Composable
private fun ClientSheet(b: Book, folder: Long, l: List<Spent>, onEdit: (Spent) -> Unit, onClose: () -> Unit) {
    val f = b.folderById[folder]
    val tint = folderTint(f)
    val m = l.sumOf { b.mins(it) }
    Sheet(onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) { Creature(keeper(b, folder), 3, 70.dp, shiny = keeperShiny(b, folder)) }
            Column(Modifier.padding(start = 12.dp)) {
                Text(f?.title ?: tr("Без папки", "No folder"), style = T.h2)
                Text(hrs(m) + (money(b, m, f?.rate ?: 0)?.let { " · $it" } ?: ""), style = T.bodyB.copy(color = tint))
                if (f != null && f.rate > 0) Text(cash(b, f.rate) + tr(" в час", " an hour"), style = T.tiny)
            }
        }
        val ph = l.groupBy { it.phase.ifBlank { tr("без этапа", "no stage") } }.mapValues { (_, x) -> x.sumOf { b.mins(it) } }.entries.sortedByDescending { it.value }
        if (ph.isNotEmpty()) Text(tr("ЭТАПЫ", "STAGES"), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        ph.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(k, style = T.small.copy(color = C.ink), modifier = Modifier.width(110.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(C.track)) {
                    Box(Modifier.fillMaxWidth((v.toFloat() / maxOf(1, m)).coerceIn(.03f, 1f)).height(10.dp).clip(RoundedCornerShape(50)).background(tint))
                }
                Text(hrs(v), style = T.smallB, modifier = Modifier.width(70.dp), textAlign = TextAlign.End)
            }
        }
        val tk = l.filter { it.taskId > 0 }.groupBy { it.taskId }.mapValues { (_, x) -> x.sumOf { b.mins(it) } }.entries.sortedByDescending { it.value }
        if (tk.isNotEmpty()) Text(tr("ДЕЛА", "TASKS"), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        tk.forEach { (t, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(b.byId[t]?.title ?: "", style = T.small.copy(color = C.ink), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hrs(v), style = T.smallB)
            }
        }
        Text(tr("ЗАПИСИ", "ENTRIES"), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        LogList(b, l, onEdit)
    }
}

/** The entries, newest first, by day. */
@Composable
private fun LogList(b: Book, list: List<Spent>, onEdit: (Spent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        list.sortedByDescending { it.start }.take(200).groupBy { b.dayOfSpent(it) }.forEach { (d, l) ->
            Row(Modifier.padding(top = 6.dp)) {
                Text(if (d == b.today) tr("Сегодня", "Today") else weekday(d).replaceFirstChar { it.uppercase() } + ", " + fmtDay(d), style = T.smallB.copy(color = C.mute), modifier = Modifier.weight(1f))
                Text(hrs(l.sumOf { b.mins(it) }), style = T.smallB.copy(color = C.mute))
            }
            l.forEach { sp -> LogRow(b, sp) { onEdit(sp) } }
        }
    }
}

/** The big stopwatch card: the pet working on the client's colour while it runs; otherwise the pet waits with «Засечь» and the last three jobs to pick up again. */
@Composable
private fun Stopwatch(b: Book, onStart: () -> Unit) {
    val c = LocalContext.current.container
    val r = b.running
    val now = rememberNow()
    var change by remember { mutableStateOf(false) }
    val tint = folderTint(b.folderById[r?.folderId ?: -1])
    val shadow = C.shadow
    Column(Modifier.fillMaxWidth().drawBehind { drawRoundRect(shadow, Offset(0f, 2.dp.toPx()), size, CornerRadius(22.dp.toPx())) }
        .clip(RoundedCornerShape(22.dp)).background(C.card).background((if (r != null) tint else C.gold).copy(alpha = .10f)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Creature(if (r != null) keeper(b, r.folderId) else "clockmaker", if (r != null) 3 else 2, 78.dp, shiny = keeperShiny(b, r?.folderId ?: -1))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                if (r != null) {
                    Text(clock(now - r.start), style = T.big.copy(fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 34.sp, color = tint))
                    Text(spentTitle(b, r), style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((r.phase.ifBlank { tr("добавить этап", "add a stage") }) + "  ✎", style = T.small, modifier = Modifier.tap { change = true })
                } else {
                    Text(tr("Засечь время", "Start the clock"), style = T.hand.copy(fontSize = 26.sp))
                    Text(tr("на любое дело или проект – и видно, куда уходят часы", "on any task or project – and see where the hours go"), style = T.small)
                }
            }
            // the big round button: start, or stop
            Box(Modifier.size(60.dp).clip(CircleShape).background(if (r != null) C.stamp else C.ok).tap { if (r != null) c.write { stopTimer() } else onStart() }, contentAlignment = Alignment.Center) {
                if (r != null) Box(Modifier.size(18.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                else Text("▶", style = T.title.copy(color = Color.White, fontSize = 24.sp))
            }
        }
        if (r == null) {
            // the last jobs, to carry on with one tap
            val recent = b.spents.sortedByDescending { it.start }.distinctBy { Triple(it.taskId, it.folderId, it.phase) }
                .filter { it.taskId == 0L || b.byId[it.taskId]?.open == true }.take(4)
            if (recent.isNotEmpty()) Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                recent.forEach { sp ->
                    Row(Modifier.clip(RoundedCornerShape(50)).background(C.card).tap { c.write { startTimer(b.byId[sp.taskId], sp.folderId, sp.phase) } }
                        .padding(start = 4.dp, end = 12.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Mini(keeper(b, sp.folderId), 26.dp, shiny = keeperShiny(b, sp.folderId))
                        Text(" ▶ " + (b.byId[sp.taskId]?.title?.take(22) ?: spentTitle(b, sp)) + (if (sp.phase.isNotBlank()) " · " + sp.phase else ""), style = T.smallB, maxLines = 1)
                    }
                }
            }
        }
    }
    if (change && r != null) StartSheet(b, r) { change = false }
}

/** The hours of each day of the week or month as little columns; today's is darker. */
@Composable
private fun DayBars(b: Book, list: List<Spent>, from: Long, to: Long) {
    val days = (from..minOf(to, from + 31)).toList()
    val per = list.groupBy { b.dayOfSpent(it) }.mapValues { (_, l) -> l.sumOf { b.mins(it) } }
    val max = maxOf(60, per.values.maxOrNull() ?: 0)
    val week = days.size <= 7
    Row(Modifier.fillMaxWidth().height(if (week) 86.dp else 64.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(if (week) 8.dp else 2.dp), verticalAlignment = Alignment.Bottom) {
        days.forEach { d ->
            val m = per[d] ?: 0
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (week && m > 0) Text(app.deskling.domain.minsShort(m), style = T.tiny.copy(fontSize = 9.sp), maxLines = 1)
                Box(Modifier.fillMaxWidth().height((44 * m / max).coerceAtLeast(if (m > 0) 3 else 1).dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    .background(if (d == b.today) C.acc else if (m > 0) C.acc.copy(alpha = .45f) else C.line))
                if (week) Text(dayShort(LocalDate.ofEpochDay(d).dayOfWeek.value - 1), style = T.tiny.copy(fontSize = 10.sp, color = if (d == b.today) C.ink else C.mute))
            }
        }
    }
}

/** One stretch in the log: from–to, what, the stage, how long. */
@Composable
private fun LogRow(b: Book, sp: Spent, onClick: () -> Unit) {
    val tint = folderTint(b.folderById[sp.folderId])
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card).tap(onClick).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(30.dp).clip(RoundedCornerShape(50)).background(tint))
        Text(hm(minOfDay(sp.start)) + "–" + if (sp.running) "…" else hm(minOfDay(sp.end)), style = T.mono.copy(color = C.ink), modifier = Modifier.padding(start = 8.dp).width(84.dp))
        Column(Modifier.weight(1f)) {
            Text(spentTitle(b, sp), style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sp.phase.isNotBlank()) Text(sp.phase, style = T.tiny)
        }
        Text(hrs(b.mins(sp)), style = T.smallB.copy(color = if (sp.running) tint else C.ink))
    }
}

// ---------------- starting and switching ----------------

/** A chip with a pet on it: a client or a task. */
@Composable
fun PetChip(kind: String, text: String, on: Boolean, color: Color, shiny: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) color.copy(alpha = .16f) else C.card)
        .border(if (on) 1.5.dp else 0.dp, if (on) color else Color.Transparent, RoundedCornerShape(12.dp)).tap(onClick)
        .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Mini(kind, 26.dp, shiny = shiny)
        Text(text, style = T.smallB.copy(color = if (on) color else C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
    }
}

/**
 * What to time, in one tap: find the task by a few letters or pick it from the list (today's first, then what is in work and coming up) –
 * a tap starts the clock at once. The stage can be marked before that (or later, on the running clock). Below – work with no task:
 * just a folder, or nothing at all. With [running] given the same sheet switches to another task, and a stage tap renames the running stretch.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartSheet(b: Book, running: Spent?, preset: Task? = null, onClose: () -> Unit) {
    val c = LocalContext.current.container
    var q by remember { mutableStateOf("") }
    var phase by remember { mutableStateOf(running?.phase ?: "") }
    var own by remember { mutableStateOf(false) }
    val folder = running?.folderId ?: preset?.folderId ?: 0L
    val pool = b.open.filter { !it.trip && !it.inbox }
    val tasks = if (q.isBlank()) (listOfNotNull(preset) + b.todayList + pool.filter { it.stage == 1 } + b.soon + b.anytime).filter { !it.trip }.distinctBy { it.id }.take(8)
        else b.open.filter { !it.trip && it.title.contains(q.trim(), true) }.take(20)
    fun start(t: Task?, f: Long) {
        c.write {
            if (running != null && running.taskId == (t?.id ?: 0L) && running.folderId == f) saveSpent(running.copy(phase = phase.trim()))
            else startTimer(t, f, phase.trim())
        }
        onClose()
    }
    Sheet(onClose) {
        Text(if (running != null) tr("На что переключиться?", "Switch to what?") else tr("Что засекаем?", "What are we timing?"), style = T.h2)
        Text(tr("Нажми на дело – часы пойдут сразу.", "Tap a task – the clock starts at once."), style = T.small)
        Field(q, { q = it }, tr("Найти дело по названию…", "Find a task by its name…"), Modifier.fillMaxWidth().padding(top = 10.dp))
        // the stage, if you keep them: marked before the tap; on a running clock it renames the stretch at once
        Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Этап:", "Stage:"), style = T.smallB.copy(color = C.mute))
            phaseChoices(b, folder).take(6).forEach { ph ->
                Pill(ph, phase == ph) { phase = if (phase == ph) "" else ph; if (running != null) c.write { saveSpent(running.copy(phase = phase)) } }
            }
            Pill(tr("свой…", "own…"), own) { own = !own }
        }
        if (own) Field(phase, { phase = it }, tr("свой этап: «макет», «вёрстка»…", "your own: «mockup», «layout»…"), Modifier.fillMaxWidth().padding(top = 6.dp))
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (tasks.isEmpty()) Text(if (q.isBlank()) tr("Открытых дел нет – можно засечь просто работу, ниже.", "No open tasks – time plain work, below.")
                else tr("Такого дела нет.", "No such task."), style = T.body.copy(color = C.mute), modifier = Modifier.padding(vertical = 8.dp))
            tasks.forEach { t ->
                val f = b.folderOf(t)
                val tint = folderTint(f)
                val now = running?.taskId == t.id
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (now) tint.copy(alpha = .14f) else C.card).tap { start(t, t.folderId) }
                    .padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) { Mini(f?.species ?: "secretary", 36.dp, shiny = f?.shiny ?: ("secretary" in b.s.shiny)) }
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(t.title, style = T.bodyB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(f?.title, when { now -> tr("идёт сейчас", "running now"); b.onToday(t) -> tr("сегодня", "today"); else -> null },
                            b.spentOn(t).takeIf { it > 0 }?.let { tr("уже ", "so far ") + hrs(it) }).joinToString(" · ").ifEmpty { tr("без папки", "no folder") },
                            style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.size(34.dp).clip(CircleShape).background(C.ok), contentAlignment = Alignment.Center) { Text("▶", style = T.smallB.copy(color = Color.White)) }
                }
            }
        }
        // work that is no task: a folder, or nothing
        Text(tr("ИЛИ БЕЗ ДЕЛА – ПРОСТО РАБОТА", "OR NO TASK – JUST WORK"), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PetChip("clockmaker", tr("▶ просто работа", "▶ just work"), false, C.acc, "clockmaker" in b.s.shiny) { start(null, 0) }
            b.folders.filter { it.closed == 0L }.forEach { f -> PetChip(f.species, "▶ " + f.title, false, folderTint(f), f.shiny) { start(null, f.id) } }
        }
    }
}

// ---------------- correcting by hand ----------------

private val LENGTHS = listOf(15, 30, 45, 60, 90, 120, 180, 240)

/** A stretch to add or correct: the day, from when, how long, what, for whom, the stage; or to delete. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpentSheet(b: Book, sp: Spent, onClose: () -> Unit) {
    val c = LocalContext.current.container
    var day by remember { mutableStateOf(b.dayOfSpent(sp)) }
    var from by remember { mutableStateOf(minOfDay(sp.start)) }
    var len by remember { mutableStateOf(if (sp.running) b.mins(sp) else ((sp.end - sp.start) / 60_000L).toInt()) }
    var task by remember { mutableStateOf(sp.taskId) }
    var folder by remember { mutableStateOf(sp.folderId) }
    var phase by remember { mutableStateOf(sp.phase) }
    var pick by remember { mutableStateOf<String?>(null) }
    val tasks = (listOfNotNull(b.byId[task]) + b.tasks.filter { !it.dropped && !it.trip && (folder == 0L || it.folderId == folder) && (it.open || it.doneDay >= b.today - 14) }
        .sortedByDescending { maxOf(it.done, it.created) }).distinctBy { it.id }.take(10)
    Sheet(onClose) {
        Text(if (sp.id == 0L) tr("Добавить время", "Add time") else tr("Запись времени", "A time entry"), style = T.h2)
        Text(tr("ДЕНЬ", "DAY"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (6 downTo 0).forEach { i -> val d = b.today - i; DayTile(b, d, day == d) { day = d } }
            app.deskling.ui.tasks.MoreTile(tr("другой\nдень", "another\nday")) { pick = "day" }
        }
        Text(tr("С КАКОГО ВРЕМЕНИ И СКОЛЬКО", "FROM WHEN AND HOW LONG"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TimeTile(from, true) { pick = "from" }
            LENGTHS.forEach { m -> Pill(hrs(m), len == m) { len = m } }
            if (len !in LENGTHS) Pill(hrs(len), true) {}
        }
        Text(tr("до ", "until ") + hm(from + len), style = T.small, modifier = Modifier.padding(top = 4.dp))
        Text(tr("ПАПКА: КЛИЕНТ ИЛИ ПРОЕКТ (НЕОБЯЗАТЕЛЬНО)", "FOLDER: CLIENT OR PROJECT (OPTIONAL)"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PetChip("clockmaker", tr("без папки", "none"), folder == 0L, C.acc, "clockmaker" in b.s.shiny) { folder = 0 }
            b.folders.filter { it.closed == 0L || it.id == folder }.forEach { f -> PetChip(f.species, f.title, folder == f.id, folderTint(f), f.shiny) { folder = f.id; if (b.byId[task]?.folderId != f.id) task = 0 } }
        }
        Text(tr("ДЕЛО", "TASK"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("без дела", "no task"), task == 0L) { task = 0 }
            tasks.forEach { t -> Pill(t.title.take(28), task == t.id, folderTint(b.folderOf(t))) { task = t.id; folder = t.folderId } }
        }
        Text(tr("ЭТАП (НЕОБЯЗАТЕЛЬНО)", "STAGE (OPTIONAL)"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            phaseChoices(b, folder).forEach { p -> Pill(p, phase == p) { phase = if (phase == p) "" else p } }
        }
        Field(phase, { phase = it }, tr("свой этап", "own stage"), Modifier.fillMaxWidth().padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))
        Btn(tr("Сохранить", "Save"), Modifier.fillMaxWidth()) {
            val st = msAt(day, from)
            c.write { saveSpent(sp.copy(taskId = task, folderId = folder, phase = phase.trim(), start = st, end = if (sp.running) 0 else st + len * 60_000L)) }
            onClose()
        }
        if (sp.id != 0L) Text(tr("Удалить запись", "Delete the entry"), style = T.smallB.copy(color = C.bad), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).tap { c.write { deleteSpent(sp) }; onClose() })
    }
    when (pick) {
        "day" -> DatePick(b, day) { x -> pick = null; if (x != null) day = x }
        "from" -> TimePick(from) { x -> pick = null; if (x != null) from = x }
    }
}

// ---------------- the table out ----------------

/** The period as a CSV table (date, from, to, minutes, hours, client, task, stage, sum), sent with the share sheet. */
private fun shareCsv(ctx: android.content.Context, b: Book, list: List<Spent>) {
    fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    val sb = StringBuilder(tr("Дата;С;До;Минуты;Часы;Папка;Дело;Этап;Сумма\n", "Date;From;To;Minutes;Hours;Client;Task;Stage;Amount\n"))
    list.filter { !it.running }.sortedBy { it.start }.forEach { sp ->
        val m = b.mins(sp); val f = b.folderById[sp.folderId]
        sb.append(LocalDate.ofEpochDay(b.dayOfSpent(sp))).append(';').append(hm(minOfDay(sp.start))).append(';').append(hm(minOfDay(sp.end))).append(';')
            .append(m).append(';').append(String.format(java.util.Locale.ROOT, "%.2f", m / 60.0).let { if (Lang.ru) it.replace('.', ',') else it }).append(';')
            .append(q(f?.title ?: "")).append(';').append(q(b.byId[sp.taskId]?.title ?: "")).append(';').append(q(sp.phase)).append(';')
            .append(if ((f?.rate ?: 0) > 0) ((m * f!!.rate + 30) / 60).toString() else "").append('\n')
    }
    val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, tr("время", "time") + "-${LocalDate.ofEpochDay(b.today)}.csv")
    // the BOM tells Excel the file is UTF-8 (written as an escape: lint won't have the bare character in the source)
    file.writeText("\uFEFF" + sb, Charsets.UTF_8)
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), tr("Таблица времени", "Time table")))
}
