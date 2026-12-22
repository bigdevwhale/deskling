package app.deskling.ui.desk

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Repeat
import app.deskling.domain.dayShort
import app.deskling.ui.tasks.dayTitle
import app.deskling.domain.monthName
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Slip
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth

/** One line in a calendar day: a task, a repeat still to come, a step of a longer task, a due date. */
private class Entry(val task: Task, val text: String, val kind: Kind)
private enum class Kind { TASK, DONE, REPEAT, STEP, DUE }

/**
 * The month as a calendar (#14), like the one on the wall or in a phone: every day with its tasks as coloured
 * strips (the folder's colour), done ones crossed out, repeats to come in outline, the steps of longer tasks and
 * due dates. A tap on a day lists it below, with «a task for this day».
 */
@Composable
fun Calendar(b: Book, nav: Nav) {
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(b.today))) }
    var day by remember { mutableLongStateOf(b.today) }
    val first = month.atDay(1).toEpochDay(); val last = month.atEndOfMonth().toEpochDay()
    val entries = remember(b, month) { entriesFor(b, first, last) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 6.dp)) {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).tap { month = month.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 18.dp) }
            Text(monthName(month.monthValue).replaceFirstChar { it.uppercase() } + if (month.year != LocalDate.ofEpochDay(b.today).year) " ${month.year}" else "",
                style = T.h3.copy(fontFamily = app.deskling.ui.theme.Serif), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            if (YearMonth.from(LocalDate.ofEpochDay(b.today)) != month) Text(tr("сегодня", "today"), style = T.smallB.copy(color = C.acc),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).tap { month = YearMonth.from(LocalDate.ofEpochDay(b.today)); day = b.today }.padding(8.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).tap { month = month.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.NEXT, C.ink, 18.dp) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            (0..6).forEach { i -> Text(dayShort(i), style = T.tiny.copy(color = if (i >= 5) C.mute else C.ink), modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val rows = (lead + month.lengthOfMonth() + 6) / 7
        for (r in 0 until rows) Row(Modifier.fillMaxWidth()) {
            for (k in 0..6) {
                val n = r * 7 + k - lead + 1
                val d = if (n in 1..month.lengthOfMonth()) month.atDay(n).toEpochDay() else -1L
                Box(Modifier.weight(1f).height(92.dp).padding(1.dp)) {
                    if (d > 0) Cell(b, d, n, entries[d].orEmpty(), d == day) { day = d }
                }
            }
        }
        // the chosen day
        val c = LocalContext.current.container
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(dayTitle(b, day), style = T.h3, modifier = Modifier.weight(1f))
            // a shift or a day off just this once (#15)
            val w = b.workday(day)
            Text(if (w) tr("сделать выходным", "make it a day off") else tr("сделать рабочим", "make it a workday"),
                style = T.smallB.copy(color = C.acc), modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .tap { c.write { settings.update { s -> s.copy(routine = s.routine.mark(day, !w)) } } }.padding(6.dp))
        }
        val list = entriesFor(b, day, day)[day].orEmpty()
        Column(Modifier.padding(horizontal = 8.dp)) {
            list.filter { it.kind == Kind.TASK || it.kind == Kind.DONE || it.kind == Kind.DUE }.map { it.task }.distinctBy { it.id }
                .forEach { t -> Slip(b, t, Modifier.padding(bottom = 6.dp), compact = true, showDay = false) { nav.push(Screen.TaskEdit(t.id)) } }
            list.filter { it.kind == Kind.STEP || it.kind == Kind.REPEAT }.forEach { e ->
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(10.dp)).background(C.card2).tap { nav.push(Screen.TaskEdit(e.task.id)) }
                    .padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (e.kind == Kind.STEP) tr("Шаг: ${e.text} – из «${e.task.title}»", "Step: ${e.text} – from «${e.task.title}»")
                        else tr("↻ ${e.text} – повторится", "↻ ${e.text} – repeats"), style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    // this one date called off, the rest go on (#48)
                    if (e.kind == Kind.REPEAT) Text(tr("отменить", "call off"), style = T.smallB.copy(color = C.bad), modifier = Modifier.clip(RoundedCornerShape(8.dp)).tap { c.write { skipDay(e.task, day) } }.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            if (list.isEmpty()) Text(tr("Пусто.", "Nothing."), style = T.small)
            if (day >= b.today) Ghost(tr("+ Дело на этот день", "+ A task for this day"), Modifier.fillMaxWidth().padding(top = 6.dp), small = true) { nav.push(Screen.TaskEdit(day = day)) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Cell(b: Book, d: Long, n: Int, list: List<Entry>, sel: Boolean, onClick: () -> Unit) {
    val today = d == b.today
    val off = !b.workday(d)
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).background(if (sel) C.accSoft else if (off) C.card2.copy(alpha = .5f) else C.card)
        .then(if (sel) Modifier.border(1.5.dp, C.acc, RoundedCornerShape(6.dp)) else Modifier).tap(onClick).padding(2.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(if (today) C.acc else Color.Transparent), contentAlignment = Alignment.Center) {
                Text("$n", style = T.tiny.copy(color = if (today) C.accInk else if (off) C.mute else C.ink, fontSize = 11.sp))
            }
        }
        val shown = list.take(3)
        shown.forEach { e -> Strip(b, e) }
        if (list.size > shown.size) Text("+${list.size - shown.size}", style = T.tiny.copy(color = C.mute, fontSize = 9.sp), modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun Strip(b: Book, e: Entry) {
    val folder = b.folderById[e.task.folderId]
    val col = folder?.let { Color(0xFF000000 or it.color) } ?: C.acc
    val (bg, ink, border) = when (e.kind) {
        Kind.TASK -> Triple(col, Color.White, null)
        Kind.DONE -> Triple(col.copy(alpha = .35f), C.ink.copy(alpha = .6f), null)
        Kind.REPEAT -> Triple(Color.Transparent, col, col)
        Kind.STEP -> Triple(col.copy(alpha = .18f), C.ink, null)
        Kind.DUE -> Triple(Color.Transparent, C.bad, C.bad)
    }
    val label = when (e.kind) { Kind.STEP -> "▸ " + e.text; else -> e.text }  // a due date is the red outline: «до:» left no room for the title
    Text(label, style = T.tiny.copy(color = ink, fontSize = 9.sp, textDecoration = if (e.kind == Kind.DONE) TextDecoration.LineThrough else null),
        maxLines = 1, overflow = TextOverflow.Clip,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp).clip(RoundedCornerShape(3.dp)).background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(3.dp)) else Modifier).padding(horizontal = 3.dp, vertical = 1.dp))
}

/** What each day from [from] to [to] holds: done work in the past, planned tasks, due dates, steps, repeats to come. */
private fun entriesFor(b: Book, from: Long, to: Long): Map<Long, List<Entry>> {
    val out = HashMap<Long, MutableList<Entry>>()
    fun add(d: Long, e: Entry) { if (d in from..to) out.getOrPut(d) { ArrayList() } += e }
    for (d in from..to) b.doneByDay[d]?.forEach { add(d, Entry(it, it.title, Kind.DONE)) }
    for (t in b.open) {
        if (t.inbox) continue
        if (t.day > 0) {
            if (t.trip) for (d in t.day..t.lastDay) add(d, Entry(t, t.title, Kind.TASK)) else add(t.day, Entry(t, t.title, Kind.TASK))
            // the copies to come of a repeating task (from tomorrow on, never in the past)
            if (t.repeat.isNotEmpty()) Repeat.days(t.repeat, t.day, maxOf(from, b.today + 1), to, b.r::works).filter { it != t.day && it !in t.skipped }
                .forEach { add(it, Entry(t, t.title, Kind.REPEAT)) }
        }
        if (t.deadline > 0 && t.deadline != t.day) add(t.deadline, Entry(t, t.title, Kind.DUE))
        if (t.shelf > 0) add(t.shelf, Entry(t, t.title, Kind.TASK))
        t.steps.filter { !it.done && it.day > 0 }.forEach { add(it.day, Entry(t, it.text, Kind.STEP)) }
        t.steps.filter { !it.done && it.by > 0 && it.by != it.day }.forEach { add(it.by, Entry(t, it.text, Kind.DUE)) } // a step's own due date (#40)
    }
    // planned first, then steps and due dates, repeats last
    out.values.forEach { l -> l.sortWith(compareBy<Entry> { it.kind.ordinal.let { k -> when (Kind.entries[k]) { Kind.TASK -> 0; Kind.STEP -> 1; Kind.DUE -> 2; Kind.DONE -> 3; Kind.REPEAT -> 4 } } }.thenBy { it.task.time }) }
    return out
}
