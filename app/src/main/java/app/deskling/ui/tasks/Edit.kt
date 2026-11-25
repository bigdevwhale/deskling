package app.deskling.ui.tasks

import android.content.Intent
import android.provider.CalendarContract
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Contexts
import app.deskling.domain.Draft
import app.deskling.domain.Parse
import app.deskling.domain.Tray
import app.deskling.domain.dayShort
import app.deskling.domain.fmtDayShort
import app.deskling.domain.hm
import app.deskling.domain.minsShort
import app.deskling.domain.monthName
import app.deskling.domain.monthShort
import app.deskling.domain.tr
import app.deskling.domain.weekday
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Pic
import app.deskling.ui.components.Btn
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
import java.time.YearMonth

/** A drawn microphone (the line icons have none). */
@Composable
fun Mic(color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
        val k = size.width / 24f
        drawRoundRect(color, androidx.compose.ui.geometry.Offset(9f * k, 3f * k), androidx.compose.ui.geometry.Size(6f * k, 11f * k), androidx.compose.ui.geometry.CornerRadius(3f * k))
        drawArc(color, 0f, 180f, false, androidx.compose.ui.geometry.Offset(6f * k, 7f * k), androidx.compose.ui.geometry.Size(12f * k, 10f * k), style = androidx.compose.ui.graphics.drawscope.Stroke(2f * k))
        drawLine(color, androidx.compose.ui.geometry.Offset(12f * k, 17f * k), androidx.compose.ui.geometry.Offset(12f * k, 21f * k), 2f * k)
    }
}

/** What the Secretary made of the line: the title and little typed tags. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Understood(b: Book, d: Draft) {
    val tags = buildList {
        if (d.trip) add("✈ " + tr("командировка", "business trip") + if (d.until > d.day && d.day > 0) " ${fmtDayShort(d.day)}–${fmtDayShort(d.until)}" else "")
        if (d.day > 0 && !(d.trip && d.until > d.day)) add(dayTitle(b, d.day).lowercase())
        if (d.time >= 0) add(hm(d.time))
        if (d.deadline > 0) add(tr("срок ", "due ") + fmtDayShort(d.deadline))
        if (d.shelf > 0) add(tr("отложить до ", "put off till ") + monthName(LocalDate.ofEpochDay(d.shelf).monthValue, false))
        if (d.someday) add(tr("когда-нибудь", "someday"))
        if (d.repeat.isNotEmpty()) add("↻ " + repeatName(d.repeat))
        if (d.urgent) add(tr("срочно", "urgent")); if (d.important) add(tr("важно", "important"))
        if (d.folder.isNotBlank()) add("#" + d.folder)
        if (d.context.isNotEmpty()) add("@" + Contexts.title(d.context))
        if (d.estimate > 0) add("≈" + minsShort(d.estimate))
        if (d.waitFor.isNotBlank()) add(tr("жду: ", "waiting: ") + d.waitFor)
    }
    val where = when {
        d.trip -> tr("в командировки", "to the trips")
        d.shelf > 0 -> tr("в отложенное – Архивариус вернёт в нужный месяц", "put off – the Archivist brings it back that month")
        d.someday -> tr("в «когда-нибудь»", "to «someday»")
        d.waitFor.isNotBlank() -> tr("в «Жду ответа»", "to «Waiting for»")
        d.day > 0 || d.deadline > 0 -> tr("в план", "into the plan")
        else -> tr("во входящие – разберём на летучке", "to the inbox – we'll sort it at the briefing")
    }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).card().padding(12.dp)) {
        Text(d.title.ifBlank { "…" }, style = T.bodyB)
        if (tags.isNotEmpty()) FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            tags.forEach { Text(it, style = T.mono.copy(color = C.blue), modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(C.blue.copy(alpha = .1f)).padding(horizontal = 6.dp, vertical = 2.dp)) }
        }
        Text("→ " + where, style = T.handS.copy(color = C.mute), modifier = Modifier.padding(top = 6.dp))
    }
}

/** A few lines that show what the Secretary understands, to tap and try. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Examples(onPick: (String) -> Unit) {
    val ex = if (app.deskling.domain.Lang.ru) listOf("Позвонить заказчику в пятницу в 15:00", "Отчёт к 15-му ~3ч !", "Заключение – напомнить в марте",
        "Командировка в Казань 3–5 марта", "Ждём ответа от Петрова #Ремонт", "Планёрка по понедельникам в 10")
    else listOf("Call the client on Friday at 3pm", "Report by the 15th ~3h !", "The appraisal – in March", "Business trip to Leeds March 3-5", "Waiting for Peters #Renovation", "Team meeting every Monday at 10")
    Text(tr("Можно так:", "Try:"), style = T.small, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ex.forEach { Text(it, style = T.small.copy(color = C.ink), modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.card2).tap { onPick(it) }.padding(horizontal = 10.dp, vertical = 6.dp)) }
    }
}

fun repeatName(r: String) = when (r) {
    "d" -> tr("каждый день", "daily"); "wd" -> tr("по будням", "weekdays"); "w" -> tr("каждую неделю", "weekly")
    "m" -> tr("каждый месяц", "monthly"); "y" -> tr("каждый год", "yearly"); else -> tr("не повторять", "once")
}

fun remindBefore(old: Task?, r: Task): Long {
    if (old == null || old.remind == 0L || old.time < 0 || old.day == 0L) return 0
    val at = java.time.LocalDate.ofEpochDay(old.day).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + old.time * 60_000L
    return (at - old.remind).coerceAtLeast(0)
}

@Composable
fun Pill(text: String, on: Boolean, color: Color = C.acc, onClick: () -> Unit) {
    Text(text, style = T.small.copy(color = if (on) Color.White else C.ink, fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else null), maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) color else C.track).tap(onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp))
}

/** Today, tomorrow and the rest of the next week as quick chips. */
@Composable
fun DayChips(b: Book, sel: Long, onPick: (Long) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (0..7).forEach { i ->
            val d = b.today + i
            val label = when (i) { 0 -> tr("сегодня", "today"); 1 -> tr("завтра", "tomorrow"); else -> dayShort(LocalDate.ofEpochDay(d).dayOfWeek.value - 1) + " " + LocalDate.ofEpochDay(d).dayOfMonth }
            Pill(label, sel == d) { onPick(d) }
        }
    }
}

/** A month on a page: tap a day. Busy days show a dot, the free hours a faint bar. */
@Composable
fun DatePick(b: Book, sel: Long, onDone: (Long?) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(if (sel > 0) sel else b.today))) }
    Popup({ onDone(null) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).tap { month = month.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 20.dp) }
            Text(monthName(month.monthValue).replaceFirstChar { it.uppercase() } + " ${month.year}", style = T.h3, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Box(Modifier.size(40.dp).clip(CircleShape).tap { month = month.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.NEXT, C.ink, 20.dp) }
        }
        MonthGrid(b, month, sel) { onDone(it) }
    }
}

@Composable
fun MonthGrid(b: Book, month: YearMonth, sel: Long, mark: (Long) -> Int = { d -> b.on(d).size + b.deadlinesOn(d).size }, onPick: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) { (0..6).forEach { Text(dayShort(it), style = T.tiny, modifier = Modifier.weight(1f), textAlign = TextAlign.Center) } }
    val first = month.atDay(1); val lead = first.dayOfWeek.value - 1
    val cells = lead + month.lengthOfMonth(); val rows = (cells + 6) / 7
    for (r in 0 until rows) Row(Modifier.fillMaxWidth()) {
        for (k in 0..6) {
            val n = r * 7 + k - lead + 1
            Box(Modifier.weight(1f).height(42.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                if (n in 1..month.lengthOfMonth()) {
                    val d = month.atDay(n).toEpochDay()
                    val on = d == sel; val today = d == b.today
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (on) C.acc else if (today) C.accSoft else Color.Transparent).tap { onPick(d) }.padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$n", style = T.smallB.copy(color = if (on) C.accInk else if (b.workday(d)) C.ink else C.mute))
                        val m = mark(d)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(minOf(m, 3)) { Box(Modifier.size(4.dp).clip(CircleShape).background(if (on) C.accInk else C.stamp)) } }
                    }
                }
            }
        }
    }
}

/** Hours and quarter hours as chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimePick(sel: Int, onDone: (Int?) -> Unit) {
    var h by remember { mutableStateOf(sel / 60) }
    var m by remember { mutableStateOf(sel % 60 / 15 * 15) }
    Popup({ onDone(null) }) {
        Text(hm(h * 60 + m), style = T.big, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            (6..23).forEach { x -> Pill("$x", h == x) { h = x } }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0, 15, 30, 45).forEach { x -> Pill(":" + x.toString().padStart(2, '0'), m == x) { m = x } } }
        Spacer(Modifier.height(14.dp))
        Btn(tr("Готово", "Done"), Modifier.fillMaxWidth()) { onDone(h * 60 + m) }
    }
}

