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

// ---------------- the capture sheet ----------------

/**
 * «Записать»: one line, typed or spoken. The Secretary reads it as you type and shows what she understood;
 * a line with no date goes to the inbox for the briefing.
 */
@Composable
fun CaptureSheet(start: String, b: Book, nav: Nav, onClose: () -> Unit) {
    val c = LocalContext.current.container
    var text by remember { mutableStateOf(start) }
    val d = remember(text, b.today) { Parse.read(text, b.today, b.nowMin) }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said -> text = (text.trim() + " " + said).trim() }
    }
    val ctx = LocalContext.current
    fun save(more: Boolean) {
        if (text.isBlank()) return
        val line = text; text = ""
        c.write {
            val t = capture(line) ?: return@write
            say(if (t.inbox) tr("Во входящие: ${t.title}", "To the inbox: ${t.title}") else tr("Записано: ${t.title}", "Written down: ${t.title}"))
        }
        if (!more) onClose()
    }
    Sheet(onClose) {
        Row(verticalAlignment = Alignment.Bottom) {
            Creature("secretary", 3, 74.dp)
            Text(tr("Что записать?", "What shall I write down?"), style = T.h2, modifier = Modifier.padding(start = 6.dp, bottom = 12.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(text, { text = it }, tr("Позвонить заказчику в пятницу в 15:00", "Call the client on Friday at 3pm"), Modifier.weight(1f), single = false, autoFocus = start.isEmpty())
            Box(Modifier.padding(start = 8.dp).size(46.dp).clip(CircleShape).background(C.accSoft).tap {
                runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (app.deskling.domain.Lang.ru) "ru-RU" else "en-US").putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Говори – я записываю", "Speak – I'm writing"))) }
                    .onFailure { c.say(tr("На телефоне нет распознавания речи", "No speech recognition on this phone")) }
            }, contentAlignment = Alignment.Center) { Mic(C.acc) }
        }
        if (text.isNotBlank()) Understood(b, d)
        else Examples { text = it }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(tr("Записать", "Write down"), Modifier.weight(1f), enabled = text.isNotBlank()) { save(false) }
            Ghost(tr("Ещё одно", "Another"), Modifier.weight(.8f), small = true) { save(true) }
        }
        Ghost(tr("Подробнее…", "More details…"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) { val tx = text; onClose(); nav.push(Screen.TaskEdit(text = tx)) }
    }
}

/** A drawn microphone (the line icons have none). */
@Composable
private fun Mic(color: Color) {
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
private fun Understood(b: Book, d: Draft) {
    val tags = buildList {
        if (d.trip) add("✈ " + tr("командировка", "business trip") + if (d.until > d.day && d.day > 0) " ${fmtDayShort(d.day)}–${fmtDayShort(d.until)}" else "")
        if (d.day > 0 && !(d.trip && d.until > d.day)) add(dayTitle(b, d.day).lowercase())
        if (d.time >= 0) add(hm(d.time))
        if (d.deadline > 0) add(tr("срок ", "due ") + fmtDayShort(d.deadline))
        if (d.shelf > 0) add(tr("под сукно до ", "shelved till ") + monthName(LocalDate.ofEpochDay(d.shelf).monthValue, false))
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
        d.shelf > 0 -> tr("Архивариусу под сукно", "to the Archivist's shelf")
        d.someday -> tr("в «когда-нибудь»", "to «someday»")
        d.waitFor.isNotBlank() -> tr("Курьеру", "to the Courier")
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
private fun Examples(onPick: (String) -> Unit) {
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

// ---------------- the task's page ----------------

/** When a task is: no date, a day, by a deadline, shelved till a month, someday. */
private enum class When { NONE, DAY, DEADLINE, SHELF, SOMEDAY }

/**
 * One task, all of it on one card: what, which folder, when, how pressing, how long, where, for whom, reminders,
 * repeats, a checklist; a trip has its dates and a packing list. The bottom row stamps it done or names it the frog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskPage(scr: Screen.TaskEdit, b: Book, nav: Nav) {
    val c = LocalContext.current.container
    val ctx = LocalContext.current
    val old = b.byId[scr.id]
    val seed = remember { if (old == null && scr.text.isNotBlank()) Parse.read(scr.text, b.today, b.nowMin) else null }
    val base = remember {
        old ?: Task(title = seed?.title ?: "", created = c.nowMs(), folderId = scr.folder, day = seed?.day ?: scr.day, time = seed?.time ?: -1,
            deadline = seed?.deadline ?: 0, shelf = seed?.shelf ?: 0, someday = seed?.someday ?: false, urgent = seed?.urgent ?: false, important = seed?.important ?: false,
            context = seed?.context ?: "", estimate = seed?.estimate ?: 0, waitFor = seed?.waitFor ?: "", kind = if (seed?.trip == true) 1 else 0, until = seed?.until ?: 0,
            repeat = seed?.repeat ?: "", inbox = false)
    }
    var t by remember(scr.id) { mutableStateOf(base) }
    var whenMode by remember { mutableStateOf(when { t.someday -> When.SOMEDAY; t.shelf > 0 -> When.SHELF; t.deadline > 0 && t.day == 0L -> When.DEADLINE; t.day > 0 -> When.DAY; else -> When.NONE }) }
    var pick by remember { mutableStateOf<String?>(null) }
    var newItem by remember { mutableStateOf("") }
    var del by remember { mutableStateOf(false) }
    val items = remember { mutableStateListOf<Pair<String, Boolean>>().apply { addAll(base.items) } }
    LaunchedEffect(Unit) { if (seed?.folder?.isNotBlank() == true) b.folders.firstOrNull { it.title.startsWith(seed.folder, true) }?.let { t = t.copy(folderId = it.id) } }

    fun result(): Task {
        var r = t.withItems(items.toList()).copy(title = t.title.trim())
        r = when (whenMode) {
            When.NONE -> r.copy(day = 0, time = -1, shelf = 0, someday = false, deadline = if (r.day == 0L) r.deadline else 0)
            When.DAY -> r.copy(shelf = 0, someday = false)
            When.DEADLINE -> r.copy(day = 0, time = -1, shelf = 0, someday = false)
            When.SHELF -> r.copy(day = 0, time = -1, someday = false)
            When.SOMEDAY -> r.copy(day = 0, time = -1, shelf = 0, someday = true)
        }
        if (r.remind > 0 && r.time >= 0 && r.day > 0 && old?.let { it.day != r.day || it.time != r.time } != false) r = r.copy(remind = c.at(r.day, r.time) - remindBefore(old, r))
        return r.copy(inbox = if (old == null) false else r.inbox && whenMode == When.NONE && r.folderId == 0L)
    }
    fun save(then: () -> Unit = { nav.pop() }) { val r = result(); if (r.title.isBlank()) return; c.write { saveTask(r) }; then() }

    Page(if (old == null) tr("Новое дело", "New task") else if (!t.open) tr("Сделано", "Done") else tr("Дело", "Task"), { if (old != null && t.title.isNotBlank() && result() != old) save() else nav.pop() }, action = {
        if (old != null) Box(Modifier.size(44.dp).clip(CircleShape).tap { del = true }, contentAlignment = Alignment.Center) { Icon(Icons.TRASH, C.mute, 20.dp) }
    }) {
        Field(t.title, { t = t.copy(title = it) }, tr("Что сделать", "What to do"), Modifier.fillMaxWidth(), style = T.h3, single = false, autoFocus = old == null && t.title.isEmpty())
        Field(t.note, { t = t.copy(note = it) }, tr("Заметка, телефон, ссылка…", "A note, a phone number, a link…"), Modifier.fillMaxWidth().padding(top = 8.dp), single = false)

        // the folder
        Section(tr("Папка", "Folder"))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("без папки", "none"), t.folderId == 0L) { t = t.copy(folderId = 0) }
            b.folders.filter { it.closed == 0L || it.id == t.folderId }.forEach { f ->
                Row(Modifier.clip(RoundedCornerShape(8.dp)).background(if (f.id == t.folderId) Color(0xFF000000 or f.color).copy(alpha = .22f) else C.card)
                    .border(1.5.dp, if (f.id == t.folderId) Color(0xFF000000 or f.color) else C.line, RoundedCornerShape(8.dp)).tap { t = t.copy(folderId = f.id) }
                    .padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Mini(f.species, 24.dp); Text(f.title, style = T.smallB, modifier = Modifier.padding(start = 3.dp))
                }
            }
        }

        // when
        Section(tr("Когда", "When"))
        Segments(listOf(tr("Без даты", "No date"), tr("День", "Day"), tr("Срок", "Due"), tr("Сукно", "Shelf"), tr("Когда-нибудь", "Someday")), whenMode.ordinal) {
            whenMode = When.entries[it]
            if (whenMode == When.DAY && t.day == 0L) t = t.copy(day = b.today)
            if (whenMode == When.DEADLINE && t.deadline == 0L) t = t.copy(deadline = b.today + 7)
            if (whenMode == When.SHELF && t.shelf <= b.today) t = t.copy(shelf = LocalDate.ofEpochDay(b.today).plusMonths(1).withDayOfMonth(1).toEpochDay())
        }
        when (whenMode) {
            When.DAY -> {
                DayChips(b, t.day) { t = t.copy(day = it) }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(dayTitle(b, t.day), style = T.bodyB, modifier = Modifier.weight(1f))
                    Text(tr("другой день", "another day"), style = T.smallB.copy(color = C.acc), modifier = Modifier.tap { pick = "day" }.padding(6.dp))
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("без времени", "any time"), t.time < 0) { t = t.copy(time = -1, remind = if (t.time >= 0) 0 else t.remind) }
                    listOf(9, 10, 12, 14, 15, 17, 19).forEach { h -> Pill(hm(h * 60), t.time == h * 60) { t = t.copy(time = h * 60) } }
                    Pill(if (t.time >= 0 && t.time % 60 != 0 || t.time / 60 !in listOf(9, 10, 12, 14, 15, 17, 19) && t.time >= 0) hm(t.time) else "…", false) { pick = "time" }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(tr("✈ командировка", "✈ business trip"), t.trip) { t = t.copy(kind = if (t.trip) 0 else 1, until = if (t.trip) 0 else maxOf(t.until, t.day)) }
                    if (t.trip) Text(tr("  по ", "  till ") + fmtDayShort(maxOf(t.until, t.day)), style = T.smallB.copy(color = C.acc), modifier = Modifier.tap { pick = "until" }.padding(6.dp))
                }
            }
            When.DEADLINE -> {
                DayChips(b, t.deadline) { t = t.copy(deadline = it) }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Сделать до: ", "Due by: ") + dayTitle(b, t.deadline).lowercase(), style = T.bodyB, modifier = Modifier.weight(1f))
                    Text(tr("другой день", "another day"), style = T.smallB.copy(color = C.acc), modifier = Modifier.tap { pick = "deadline" }.padding(6.dp))
                }
            }
            When.SHELF -> {
                Text(tr("Архивариус уберёт дело и принесёт его обратно первого числа месяца.", "The Archivist puts it away and brings it back on the first of the month."), style = T.small, modifier = Modifier.padding(top = 6.dp))
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val m0 = YearMonth.from(LocalDate.ofEpochDay(b.today)).plusMonths(1)
                    (0 until 12).forEach { i ->
                        val m = m0.plusMonths(i.toLong()); val d = m.atDay(1).toEpochDay()
                        Pill(monthShort(m.monthValue) + if (m.year != m0.year && m.monthValue == 1) " ${m.year}" else "", t.shelf == d) { t = t.copy(shelf = d) }
                    }
                }
            }
            When.SOMEDAY -> Text(tr("Без срока. Архивариус покажет его на пятничной планёрке.", "No date. The Archivist will show it at the Friday review."), style = T.small, modifier = Modifier.padding(top = 6.dp))
            When.NONE -> Text(if (old == null) tr("Дело без даты: появится в «Без даты».", "No date: it goes to «Anytime».") else "", style = T.small, modifier = Modifier.padding(top = 6.dp))
        }
        if (whenMode == When.DAY && t.deadline > 0) Text(tr("Срок: ", "Due: ") + fmtDayShort(t.deadline), style = T.small.copy(color = C.bad), modifier = Modifier.padding(top = 4.dp).tap { pick = "deadline" })

        // the trays (a trip is not in them)
        if (!t.trip) Section(tr("Лоток", "Tray"))
        if (!t.trip) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("срочно", "urgent"), t.urgent, C.bad) { t = t.copy(urgent = !t.urgent) }
            Pill(tr("важно", "important"), t.important, C.gold) { t = t.copy(important = !t.important) }
            Text("→ " + Tray.of(t).title, style = T.handS.copy(color = C.mute), modifier = Modifier.padding(start = 6.dp, top = 4.dp))
        }

        // how long
        Section(tr("Сколько времени", "How long"))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("не знаю", "not sure"), t.estimate == 0) { t = t.copy(estimate = 0) }
            listOf(10, 15, 30, 45, 60, 90, 120, 180, 240, 480).forEach { m -> Pill(minsShort(m), t.estimate == m) { t = t.copy(estimate = m) } }
        }

        // where / how
        Section(tr("Где или как", "Where or how"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(tr("неважно", "any"), t.context.isEmpty()) { t = t.copy(context = "") }
            (Contexts.std + b.s.contexts).distinct().forEach { k -> Pill("@" + Contexts.title(k), t.context == k) { t = t.copy(context = k) } }
        }

        // the Courier's
        Section(tr("Поручено или жду ответа", "Handed off or waiting"))
        Field(t.waitFor, { t = t.copy(waitFor = it) }, tr("От кого жду: Петров, бухгалтерия…", "Waiting for: Peters, accounts…"), Modifier.fillMaxWidth())

        // reminders and repeats
        if (whenMode == When.DAY) {
            Section(tr("Напомнить", "Remind"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val at = if (t.time >= 0) c.at(t.day, t.time) else c.at(t.day, b.r.open)
                Pill(tr("нет", "no"), t.remind == 0L) { t = t.copy(remind = 0) }
                Pill(if (t.time >= 0) tr("в ${hm(t.time)}", "at ${hm(t.time)}") else tr("утром в ${hm(b.r.open)}", "at ${hm(b.r.open)}"), t.remind == at) { t = t.copy(remind = at) }
                if (t.time >= 0) {
                    Pill(tr("за 15 мин", "15 min before"), t.remind == at - 15 * 60_000L) { t = t.copy(remind = at - 15 * 60_000L) }
                    Pill(tr("за час", "an hour before"), t.remind == at - 3_600_000L) { t = t.copy(remind = at - 3_600_000L) }
                    Pill(tr("накануне", "the day before"), t.remind == at - 86_400_000L) { t = t.copy(remind = at - 86_400_000L) }
                }
            }
            Section(tr("Повторять", "Repeat"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("", "d", "wd", "w", "m", "y").forEach { r -> Pill(repeatName(r), t.repeat == r) { t = t.copy(repeat = r) } }
            }
        }

        // the checklist (a trip's packing list)
        Section(if (t.trip) tr("Собрать в дорогу", "To pack") else tr("Пункты", "Checklist"))
        items.forEachIndexed { i, (s, on) ->
            Row(Modifier.fillMaxWidth().tap { items[i] = s to !on }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).clip(RoundedCornerShape(4.dp)).border(1.5.dp, C.frame, RoundedCornerShape(4.dp)).background(if (on) C.accSoft else Color.Transparent), contentAlignment = Alignment.Center) {
                    if (on) Icon(Icons.CHECK, C.acc, 16.dp)
                }
                Text(s, style = T.body.copy(color = if (on) C.mute else C.ink), modifier = Modifier.weight(1f).padding(start = 10.dp))
                Box(Modifier.size(30.dp).tap { items.removeAt(i) }, contentAlignment = Alignment.Center) { Icon(Icons.CLOSE, C.mute, 14.dp) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(newItem, { newItem = it }, if (t.trip) tr("Паспорт, зарядка, костюм…", "Passport, charger, suit…") else tr("Добавить пункт", "Add an item"), Modifier.weight(1f))
            Box(Modifier.padding(start = 6.dp).size(42.dp).clip(CircleShape).background(C.accSoft).tap { if (newItem.isNotBlank()) { items.add(newItem.trim() to false); newItem = "" } }, contentAlignment = Alignment.Center) { Icon(Icons.PLUS, C.acc, 20.dp) }
        }
        if (t.trip && items.isEmpty()) Text(tr("Взять стандартный список", "Use the standard list"), style = T.smallB.copy(color = C.acc), modifier = Modifier.padding(top = 6.dp).tap {
            items.addAll((if (app.deskling.domain.Lang.ru) listOf("Паспорт", "Билеты", "Зарядка", "Ноутбук", "Документы для встречи", "Командировочное удостоверение", "Смена одежды")
                else listOf("Passport", "Tickets", "Charger", "Laptop", "Papers for the meeting", "Expense forms", "A change of clothes")).map { it to false })
        })

        Spacer(Modifier.height(18.dp))
        if (old == null) Btn(tr("Записать", "Save"), Modifier.fillMaxWidth(), enabled = t.title.isNotBlank()) { save() }
        else if (t.open) {
            Btn(tr("Исполнено", "Done"), Modifier.fillMaxWidth(), color = C.stamp) { val r = result(); c.write { saveTask(r); complete(r); say(tr("Исполнено: ", "Done: ") + r.title) }; nav.pop() }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ghost(if (old.frog == b.today) tr("Не лягушка", "Not the frog") else tr("Лягушка дня", "Frog of the day"), Modifier.weight(1f), small = true) {
                    val r = result(); c.write { saveTask(r); setFrog(if (old.frog == b.today) null else r.copy(id = old.id)) }; nav.pop()
                }
                Ghost(tr("Сохранить", "Save"), Modifier.weight(1f), small = true) { save() }
            }
            if (t.day > 0) Ghost(tr("В календарь телефона", "To the phone calendar"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) {
                val start = if (t.time >= 0) c.at(t.day, t.time) else c.at(t.day, 0)
                runCatching { ctx.startActivity(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, t.title)
                    .putExtra(CalendarContract.Events.DESCRIPTION, t.note).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + (if (t.estimate > 0) t.estimate else 60) * 60_000L)
                    .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, t.time < 0)) }
            }
        } else Ghost(tr("Вернуть в работу", "Reopen"), Modifier.fillMaxWidth()) { c.write { reopen(t) }; nav.pop() }
    }

    when (pick) {
        "day" -> DatePick(b, t.day) { d -> pick = null; if (d != null) t = t.copy(day = d, until = if (t.trip) maxOf(t.until, d) else t.until) }
        "until" -> DatePick(b, maxOf(t.until, t.day)) { d -> pick = null; if (d != null) t = t.copy(until = maxOf(d, t.day)) }
        "deadline" -> DatePick(b, if (t.deadline > 0) t.deadline else b.today) { d -> pick = null; if (d != null) t = t.copy(deadline = d) }
        "time" -> TimePick(if (t.time >= 0) t.time else 9 * 60) { m -> pick = null; if (m != null) t = t.copy(time = m) }
    }
    if (del && old != null) Popup({ del = false }) {
        Text(tr("Удалить дело?", "Delete the task?"), style = T.h2)
        Text(tr("Его не будет ни в списках, ни в отчётах. Если просто не нужно – лучше в корзину: так оно хотя бы посчитается как разобранное.",
            "It goes from the lists and the reports. If it's just not needed, the basket is better: it still counts as sorted."), style = T.body, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(14.dp))
        Btn(tr("В корзину", "To the basket"), Modifier.fillMaxWidth()) { del = false; c.write { drop(old) }; nav.pop() }
        Ghost(tr("Удалить совсем", "Delete for good"), Modifier.fillMaxWidth().padding(top = 8.dp), color = C.bad) { del = false; c.write { deleteTask(old) }; nav.pop() }
    }
}

private fun remindBefore(old: Task?, r: Task): Long {
    if (old == null || old.remind == 0L || old.time < 0 || old.day == 0L) return 0
    val at = java.time.LocalDate.ofEpochDay(old.day).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + old.time * 60_000L
    return (at - old.remind).coerceAtLeast(0)
}

@Composable
fun Pill(text: String, on: Boolean, color: Color = C.acc, onClick: () -> Unit) {
    Text(text, style = T.smallB.copy(color = if (on) Color.White else C.ink), maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) color else C.card).border(1.dp, if (on) color else C.line, RoundedCornerShape(8.dp)).tap(onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp))
}

/** Today, tomorrow and the rest of the next week as quick chips. */
@Composable
private fun DayChips(b: Book, sel: Long, onPick: (Long) -> Unit) {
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

