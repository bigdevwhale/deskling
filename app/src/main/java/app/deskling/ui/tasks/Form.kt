package app.deskling.ui.tasks

import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import app.deskling.ui.components.ruled
import app.deskling.domain.dayOf
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.deskling.container
import app.deskling.data.Task
import app.deskling.data.tagsOf
import app.deskling.data.mergeEdits
import app.deskling.domain.Book
import app.deskling.domain.Contexts
import app.deskling.domain.Lang
import app.deskling.domain.Parse
import app.deskling.domain.Tray
import app.deskling.domain.dayShort
import app.deskling.domain.fmtDayShort
import app.deskling.domain.hm
import app.deskling.domain.minsShort
import app.deskling.domain.mins
import app.deskling.domain.monthName
import app.deskling.domain.monthShort
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Ico
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Pic
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.Popup
import app.deskling.ui.components.Sheet
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth

// ---------------- the capture sheet ----------------

/**
 * «Записать»: one line, typed or spoken, and a row of quick buttons for those who'd rather tap than spell out «в пятницу в 15:00».
 * What the buttons set wins over what the words say; what the Secretary understood shows as tags under the field.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptureSheet(start: String, b: Book, nav: Nav, onClose: () -> Unit) {
    val c = LocalContext.current.container
    var text by remember { mutableStateOf(start) }
    var oDay by remember { mutableStateOf<Long?>(null) }
    var oTime by remember { mutableStateOf<Int?>(null) }
    var oFolder by remember { mutableStateOf<Long?>(null) }
    var oImp by remember { mutableStateOf(false) }
    var oUrg by remember { mutableStateOf(false) }
    var oEst by remember { mutableStateOf<Int?>(null) }
    var pick by remember { mutableStateOf<String?>(null) }
    val parsed = remember(text, b.today) { Parse.read(text, b.today, b.nowMin) }
    val d = parsed.let { p ->
        var r = p.copy(day = oDay ?: p.day, time = oTime ?: p.time, important = p.important || oImp, urgent = p.urgent || oUrg, estimate = oEst ?: p.estimate,
            folder = if (oFolder != null) "" else p.folder)
        if (oTime != null && r.day == 0L) r = r.copy(day = if (oTime!! > b.nowMin) b.today else b.today + 1)
        r
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said -> text = (text.trim() + " " + said).trim() }
    }
    fun reset() { text = ""; oDay = null; oTime = null; oFolder = null; oImp = false; oUrg = false; oEst = null }
    fun save(more: Boolean) {
        if (d.title.isBlank()) return
        val draft = d; val folder = oFolder
        reset()
        c.write {
            var t = fromDraft(draft)
            if (folder != null) t = t.copy(folderId = folder, inbox = t.inbox && folder == 0L)
            t = saveTask(t)
            say(if (t.inbox) tr("Во входящие: ${t.title}", "To the inbox: ${t.title}") else tr("Записано: ${t.title}", "Written down: ${t.title}"))
        }
        if (!more) onClose()
    }
    Sheet(onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mini("secretary", 34.dp)
            Text(tr("Что записать?", "What shall I write down?"), style = T.h2, modifier = Modifier.padding(start = 8.dp))
        }
        // the sheet of paper to write on, the microphone in its corner
        Box(Modifier.fillMaxWidth().padding(top = 12.dp).card()) {
            Field(text, { text = it }, tr("Позвонить заказчику в пятницу в 15:00", "Call the client on Friday at 3pm"), Modifier.fillMaxWidth().padding(end = 48.dp),
                style = T.body.copy(fontSize = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp)), single = false, autoFocus = start.isEmpty())
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(40.dp).clip(CircleShape).background(C.accSoft).tap {
                runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.ru) "ru-RU" else "en-US").putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Говори – я записываю", "Speak – I'm writing"))) }
                    .onFailure { c.say(tr("На телефоне нет распознавания речи", "No speech recognition on this phone")) }
            }, contentAlignment = Alignment.Center) { Mic(C.acc) }
        }
        if (text.isEmpty()) Text(tr("Пиши как говоришь – дату, время и #папку я пойму сама.", "Write the way you speak – I'll understand the date, time and #folder."),
            style = T.small, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
        // quick taps, all in sight (nothing to scroll): the day on the first line, then the folder, how long, importance
        FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            QuickBtn(null, tr("Сегодня", "Today"), d.day == b.today, Modifier, C.stamp) { oDay = b.today }
            QuickBtn(null, tr("Завтра", "Tomorrow"), d.day == b.today + 1, Modifier, C.stamp) { oDay = b.today + 1 }
            val other = d.day > b.today + 1 || d.time >= 0
            QuickBtn("calendar", if (other) listOfNotNull(if (d.day > b.today + 1) shortDay(b, d.day) else null, if (d.time >= 0) hm(d.time) else null).joinToString(", ")
                else tr("Другой день", "Another day"), other, Modifier, C.stamp) { pick = "when" }
            val fTitle = oFolder?.let { b.folderById[it]?.title } ?: d.folder.takeIf { it.isNotBlank() }
            QuickBtn("folder", fTitle ?: tr("Папка", "Folder"), fTitle != null, Modifier) { pick = "folder" }
            QuickBtn("hourglass", if (d.estimate > 0) minsShort(d.estimate) else tr("Сколько", "How long"), d.estimate > 0, Modifier) { pick = "est" }
            QuickBtn(null, tr("★ Важное", "★ Important"), d.important, Modifier, C.gold) { oImp = !oImp }
        }
        // how it will be written down: a little card, and where it goes
        if (d.title.isNotBlank()) Preview(b, d, oFolder)
        // the button right under it, so the keyboard never hides it
        Btn(tr("Записать", "Write it down"), Modifier.fillMaxWidth().padding(top = 12.dp), enabled = d.title.isNotBlank()) { save(false) }
        if (d.title.isNotBlank()) Text(tr("Записать и добавить ещё одно", "Write it and add another"), style = T.smallB.copy(color = C.acc), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).tap { save(true) })
        if (text.isBlank()) Examples { text = it }
    }
    when (pick) {
        "when" -> Popup({ pick = null }) {
            Text(tr("Когда", "When"), style = T.h2)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..6).forEach { i -> val x = b.today + i; DayTile(b, x, d.day == x) { oDay = x } }
                MoreTile(tr("другой\nдень", "another\nday")) { pick = "day" }
            }
            Text(tr("ВРЕМЯ", "TIME"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeTile(-1, d.time < 0) { oTime = null }
                listOf(9, 10, 12, 14, 15, 17, 19).forEach { h -> TimeTile(h * 60, d.time == h * 60) { oTime = h * 60 } }
                MoreTile(tr("другое", "other")) { pick = "time" }
            }
            Btn(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(top = 16.dp)) { pick = null }
        }
        "day" -> DatePick(b, if (d.day > 0) d.day else b.today) { x -> pick = "when"; if (x != null) oDay = x }
        "time" -> TimePick(if (d.time >= 0) d.time else 10 * 60) { x -> pick = "when"; if (x != null) oTime = x }
        "est" -> Popup({ pick = null }) {
            Text(tr("Сколько займёт?", "How long will it take?"), style = T.h2)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ESTIMATES.forEach { m -> EstTile(m, minsShort(m), d.estimate == m) { oEst = m; pick = null } }
            }
        }
        "folder" -> Popup({ pick = null }) {
            Text(tr("В какую папку?", "Which folder?"), style = T.h2)
            Spacer(Modifier.height(8.dp))
            FolderList(b, oFolder ?: 0L) { oFolder = it; pick = null }
        }
    }
}

/** «пт 27», «сегодня», «завтра». */
private fun shortDay(b: Book, d: Long) = when (d - b.today) { 0L -> tr("сегодня", "today"); 1L -> tr("завтра", "tomorrow")
    else -> dayShort(LocalDate.ofEpochDay(d).dayOfWeek.value - 1) + " " + LocalDate.ofEpochDay(d).dayOfMonth }

/** A quiet button under the field: a pixel icon and a word (or what is set), tinted when set. */
@Composable
private fun QuickBtn(icon: String?, label: String, on: Boolean, modifier: Modifier, tint: Color = C.acc, onClick: () -> Unit) {
    Row(modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).background(if (on) tint.copy(alpha = .14f) else C.card).tap(onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) { Ico(icon, 18.dp); Spacer(Modifier.size(4.dp)) }
        Text(label, style = (if (icon == null) T.h3 else T.smallB).copy(color = if (on) tint else C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The task as it will be written down: a little card in its folder's colour with its clerk, what was understood, and where it goes. */
@Composable
private fun Preview(b: Book, d: app.deskling.domain.Draft, oFolder: Long?) {
    val folder = oFolder?.let { b.folderById[it] } ?: d.folder.takeIf { it.isNotBlank() }?.let { n -> (b.folders.firstOrNull { it.closed == 0L && it.title.startsWith(n, true) } ?: b.folders.firstOrNull { it.closed == 0L && it.title.contains(n, true) }) }
    val tint = folder?.let { Color(0xFF000000 or it.color) } ?: C.acc
    val parts = buildList {
        if (d.trip) add(tr("командировка", "business trip") + if (d.until > d.day && d.day > 0) " ${fmtDayShort(d.day)}–${fmtDayShort(d.until)}" else "")
        if (d.deadline > 0) add(tr("срок до ", "due ") + fmtDayShort(d.deadline))
        if (d.estimate > 0) add("≈ " + minsShort(d.estimate))
        if (d.repeat.isNotEmpty()) add(repeatName(d.repeat))
        if (d.context.isNotEmpty()) add(Contexts.titles(d.context))
        if (d.important) add(tr("важное", "important"))
        if (folder == null && d.folder.isNotBlank()) add(tr("новая папка «${d.folder}»", "new folder «${d.folder}»"))
    }
    val where = when {
        d.shelf > 0 -> tr("отложу до ", "put off till ") + monthName(LocalDate.ofEpochDay(d.shelf).monthValue, false)
        d.someday -> tr("в «Когда-нибудь»", "to «Someday»")
        d.waitFor.isNotBlank() -> tr("в «Жду ответа» от ", "waiting for ") + d.waitFor
        d.day > 0 -> tr("в план: ", "planned: ") + dayTitle(b, d.day).lowercase().substringBefore(',') + if (d.time >= 0) tr(" в ", " at ") + hm(d.time) else ""
        d.deadline > 0 -> tr("без дня, но со сроком", "no day, but a due date")
        else -> tr("во «Входящие» – разберём на летучке", "to the inbox – we'll sort it at the briefing")
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(C.card).drawBehind { drawRect(tint, Offset.Zero, Size(5.dp.toPx(), size.height)) }
        .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Mini(folder?.species ?: "secretary", 36.dp, shiny = folder?.shiny ?: ("secretary" in b.s.shiny))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(d.title, style = T.bodyB, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("→ " + where, style = T.smallB.copy(color = tint), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** What the Secretary understood, as one plain sentence and where the task will go. */
@Composable
private fun Plainly(b: Book, d: app.deskling.domain.Draft) {
    val parts = buildList {
        if (d.trip) add(tr("командировка", "business trip") + if (d.until > d.day && d.day > 0) " ${fmtDayShort(d.day)}–${fmtDayShort(d.until)}" else "")
        if (d.day > 0 && !(d.trip && d.until > d.day)) add(dayTitle(b, d.day).lowercase() + if (d.time >= 0) ", " + hm(d.time) else "")
        if (d.deadline > 0) add(tr("до ", "by ") + fmtDayShort(d.deadline))
        if (d.shelf > 0) add(tr("отложить до ", "put off till ") + monthName(LocalDate.ofEpochDay(d.shelf).monthValue, false))
        if (d.someday) add(tr("когда-нибудь", "someday"))
        if (d.repeat.isNotEmpty()) add(repeatName(d.repeat))
        if (d.waitFor.isNotBlank()) add(tr("жду ответа: ", "waiting for: ") + d.waitFor)
        if (d.context.isNotEmpty()) add("@" + Contexts.titles(d.context))
    }
    val where = when {
        d.shelf > 0 || d.someday -> tr("в «Отложено»", "to «Put off»")
        d.waitFor.isNotBlank() -> tr("в «Жду ответа»", "to «Waiting for»")
        d.day > 0 || d.deadline > 0 -> tr("в план", "into the plan")
        else -> tr("во «Входящие»", "to the inbox")
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp)) {
        Text(d.title.ifBlank { "…" }, style = T.bodyB)
        Text((parts + where).joinToString(" · "), style = T.small, modifier = Modifier.padding(top = 2.dp))
    }
}

private val ESTIMATES = listOf(10, 15, 30, 45, 60, 90, 120, 180, 240, 480)

/** The folders as rows to pick one, «без папки» first. */
@Composable
private fun FolderList(b: Book, sel: Long, onPick: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (sel == 0L) C.accSoft else Color.Transparent).tap { onPick(0) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Pic("ic_tray", 28.dp); Text(tr("Без папки", "No folder"), style = T.bodyB, modifier = Modifier.padding(start = 10.dp))
    }
    b.folders.filter { it.closed == 0L || it.id == sel }.forEach { f ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (sel == f.id) Color(0xFF000000 or f.color).copy(alpha = .18f) else Color.Transparent)
            .tap { onPick(f.id) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Mini(f.species, 28.dp, shiny = f.shiny)
            Text(f.title, style = T.bodyB, modifier = Modifier.padding(start = 10.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFF000000 or f.color)))
        }
    }
}

// ---------------- the task's page: a form with lines ----------------

/** When a task is: no date, a day, by a deadline, shelved till a month, someday. */
private enum class When { NONE, DAY, DEADLINE, SHELF, SOMEDAY }

/**
 * A task as an office form: the title and a note on top, then one line per field – «Когда: пт 27 ноября, 15:00 ›» –
 * each opening its own small sheet where every choice is in sight. The form fits one screen; the stamp buttons sit below.
 * Going back saves what was changed.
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
            repeat = seed?.repeat ?: "", inbox = false, folderIdFrom(b, seed?.folder)).copy(tags = seed?.tags?.joinToString(", ") ?: "")
    }
    var t by remember(scr.id) { mutableStateOf(base) }
    var sheet by remember { mutableStateOf(scr.sheet) }
    // a new task: what is typed in the title is understood as you type (the date, time, #folder, ~how long) – until a line is set by hand
    var touched by remember { mutableStateOf(old != null) }
    androidx.compose.runtime.LaunchedEffect(sheet) { if (sheet != null) touched = true }
    var del by remember { mutableStateOf(false) }
    // tags picked by hand on a new task: kept when the title is understood again
    var picked by remember { mutableStateOf(base.tags) }
    val items = remember { mutableStateListOf<Pair<String, Boolean>>().apply {
        addAll(base.items)
        // a new task in a folder with a ready list starts with its steps
        if (old == null && isEmpty()) b.s.folderLists[base.folderId.toString()]?.let { b.s.list(it) }?.let { l -> addAll(l.items.map { it to false }) }
    } }
    // each step's own day (#10), by its text
    val stepDays = remember { mutableStateMapOf<String, Long>().apply { base.steps.forEach { if (it.day > 0) put(it.text, it.day) } } }
    var dayFor by remember { mutableStateOf<String?>(null) }
    // «Когда» taken from the nearest step (#37): only while nothing was set by hand, and following the steps till it is
    var auto by remember { mutableStateOf(false) }
    fun firstStep(): Long = items.filter { !it.second }.mapNotNull { stepDays[it.first] }.minOrNull() ?: 0
    fun whenBySteps() {
        val first = firstStep()
        if (auto || (t.day == 0L && t.deadline == 0L && t.shelf == 0L && !t.someday)) { t = t.copy(day = first, inbox = if (first > 0) false else t.inbox); auto = first > 0 }
    }
    // each step's own due date (#40): «смета» needed by Friday, though the task itself is due later
    val stepBys = remember { mutableStateMapOf<String, Long>().apply { base.steps.forEach { if (it.by > 0) put(it.text, it.by) } } }
    // each step's own minutes (#21), by its text
    val stepMins = remember { mutableStateMapOf<String, Int>().apply { base.steps.forEach { if (it.min > 0) put(it.text, it.min) } } }
    var minFor by remember { mutableStateOf<String?>(null) }
    // what the form had when last written: only what changed since goes onto the task as it is now (#22)
    var since by remember { mutableStateOf<Task?>(null) }
    val mode = when { t.someday -> When.SOMEDAY; t.shelf > 0 -> When.SHELF; t.day > 0 -> When.DAY; t.deadline > 0 -> When.DEADLINE; else -> When.NONE }

    fun result(): Task {
        var r = t.withItems(items.toList(), stepDays.toMap(), stepMins.toMap(), stepBys.toMap()).copy(title = t.title.trim())
        if (r.remind > 0 && r.time >= 0 && r.day > 0 && old?.let { it.day != r.day || it.time != r.time } != false) r = r.copy(remind = c.at(r.day, r.time) - remindBefore(old, r))
        if (r.day == 0L) r = r.copy(remind = 0, repeat = if (r.deadline > 0) r.repeat else "")
        return r.copy(inbox = if (old == null) mode == When.NONE && r.folderId == 0L && r.waitFor.isBlank() else r.inbox && mode == When.NONE && r.folderId == 0L)
    }
    /** The title as typed, with what it says put into the lines (for a new task, while they weren't set by hand). */
    fun understood(v: String): Task {
        if (old != null || touched) return t.copy(title = v)
        val d = Parse.read(v, b.today, b.nowMin)
        return t.copy(title = v, day = d.day, time = d.time, deadline = d.deadline, shelf = d.shelf, someday = d.someday, urgent = d.urgent, important = d.important,
            context = d.context, estimate = d.estimate, waitFor = d.waitFor, kind = if (d.trip) 1 else 0, until = d.until, repeat = d.repeat,
            folderId = folderIdFrom(b, d.folder).takeIf { it > 0 } ?: scr.folder, remind = if (d.day > 0 && d.time >= 0) c.at(d.day, d.time) else 0,
            tags = tagsOf(picked + "," + d.tags.joinToString(",") + "," + (d.folder.takeIf { f -> b.allTags.any { it.equals(f, true) } && folderIdFrom(b, f) == 0L } ?: "")).joinToString(", "))
    }
    /** A new task written down: the title without the date words, a reminder at its hour, a new folder for an unknown #tag. */
    fun saveNew(more: Boolean) {
        val d = Parse.read(t.title, b.today, b.nowMin)
        var r = result().copy(title = d.title.ifBlank { t.title.trim() })
        if (r.day > 0 && r.time >= 0 && r.remind == 0L) r = r.copy(remind = c.at(r.day, r.time))
        c.write {
            val fd = fromDraft(d)
            val f = if (r.folderId == 0L && d.folder.isNotBlank()) fd.folderId else r.folderId
            val saved = saveTask(r.copy(folderId = f, inbox = r.inbox && f == 0L, tags = tagsOf(r.tags + "," + fd.tags).joinToString(", ")))
            say(if (saved.inbox) tr("Во входящие: ", "To the inbox: ") + saved.title else tr("Записано: ", "Written down: ") + saved.title)
        }
        if (more) nav.replace(Screen.TaskEdit(folder = scr.folder)) else nav.pop()
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said -> t = understood((t.title.trim() + " " + said).trim()) }
    }
    /** The form's state as it started, written the same way as result() (so an untouched form is not «changed»). */
    val start = remember { result() }
    /** Changed since opened or last written. */
    fun dirty() = old != null && t.title.isNotBlank() && result() != (since ?: start)
    /** The edits put onto the task as it is in the office now (the frog, a ticked step, the stopwatch's stage stay); counted as written. */
    fun commit(): Task {
        val r = result(); val cur = b.byId[scr.id]
        val m = if (cur == null) r else mergeEdits(since ?: start, r, cur)
        since = r
        return m
    }
    fun back() {
        if (old == null) { if (t.title.isNotBlank()) { val r = result(); c.write { saveTask(r) } } }
        else if (dirty()) { val r = commit(); c.write { saveTask(r); say(tr("Изменения сохранены", "Changes saved")) } }
        nav.pop()
    }

    androidx.activity.compose.BackHandler { back() }
    Column(Modifier.fillMaxSize().background(C.bg).tap {}.statusBarsPadding().navigationBarsPadding().imePadding()) {
        val folder = b.folderById[t.folderId]
        val tint = folder?.let { Color(0xFF000000 or it.color) } ?: C.acc
        val press = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).tap { back() }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 22.dp) }
                Text(if (old == null) tr("Новое дело", "New task") else dayTitle(b, dayOf(t.created)).let { tr("записано " + it.lowercase(), "written " + it) }, style = T.small, modifier = Modifier.weight(1f))
                // changes are kept on the way back anyway; the button says so and keeps them right away (#22)
                // an open task being edited has «Save» as the big button below and «Done» up here, swapped (#32)
                if (dirty() && old != null && t.open) Text(tr("Исполнено", "Done"), style = T.smallB.copy(color = Color.White), modifier = Modifier.clip(RoundedCornerShape(50)).background(C.stamp)
                    .tap { val r = commit(); c.write { val s = saveTask(r); done(s, tr("Исполнено: ", "Done: ") + s.title) }; nav.pop() }.padding(horizontal = 14.dp, vertical = 8.dp))
                else if (dirty()) Text(tr("Сохранить", "Save"), style = T.smallB.copy(color = Color.White), modifier = Modifier.clip(RoundedCornerShape(50)).background(C.ok)
                    .tap { val r = commit(); c.write { saveTask(r); say(tr("Сохранено", "Saved")) } }.padding(horizontal = 14.dp, vertical = 8.dp))
                if (old != null) Box(Modifier.size(44.dp).clip(CircleShape).tap { del = true }, contentAlignment = Alignment.Center) { Icon(Icons.TRASH, C.mute, 20.dp) }
            }
            // the card on the desk, its folder's tab on top, the clerk looking over its edge
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                Column(Modifier.padding(top = 78.dp)) {
                    // the tab
                    Row(Modifier.padding(start = 14.dp).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).background(tint).tap { sheet = "folder" }
                        .padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(folder?.title ?: tr("Без папки", "No folder"), style = T.smallB.copy(color = Color.White), maxLines = 1)
                        Text("  ▾", style = T.tiny.copy(color = Color.White))
                    }
                    Box {
                        Column(Modifier.fillMaxWidth().drawBehind { drawRoundRect(C.shadow, Offset(0f, 3.dp.toPx()), size, CornerRadius(10.dp.toPx())) }
                            .clip(RoundedCornerShape(10.dp)).background(C.card).drawBehind { drawRect(tint, Offset.Zero, Size(size.width, 4.dp.toPx())) }.padding(18.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (b.isFrog(t) && t.open) Badge(if (t.frogStep.isEmpty()) tr("🐸 трудное дело дня", "🐸 hardest task") else tr("🐸 трудный шаг: ${t.frogStep}", "🐸 hardest step: ${t.frogStep}"), C.ok)
                                if (b.overdue(t)) Badge(tr("просрочено", "overdue"), C.bad)
                                if (t.trip) Badge(tr("командировка", "business trip"), C.blue)
                            }
                            Row(verticalAlignment = Alignment.Top) {
                                Plain(t.title, { t = understood(it) }, if (old == null) tr("Что сделать? Можно так: «позвонить Петрову завтра в 15:00»", "What to do? Like: «call Peters tomorrow at 3pm»")
                                    else tr("Что сделать?", "What to do?"), T.title.copy(fontFamily = app.deskling.ui.theme.Serif, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                                    Modifier.weight(1f).padding(top = 6.dp), autoFocus = old == null && t.title.isEmpty())
                                if (old == null) Box(Modifier.padding(start = 6.dp, top = 6.dp).size(40.dp).clip(CircleShape).background(C.accSoft).tap {
                                    runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.ru) "ru-RU" else "en-US").putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Говори – я записываю", "Speak – I'm writing"))) }
                                        .onFailure { c.say(tr("На телефоне нет распознавания речи", "No speech recognition on this phone")) }
                                }, contentAlignment = Alignment.Center) { Mic(C.acc) }
                            }
                            // a new task: the title as it will be written, without the date words
                            if (old == null && t.title.isNotBlank()) {
                                val clean = remember(t.title) { Parse.read(t.title, b.today, b.nowMin).title }
                                if (clean.isNotBlank() && clean != t.title.trim()) Text(tr("Запишу как «$clean»", "Will write down «$clean»"), style = T.small, modifier = Modifier.padding(top = 2.dp))
                            }
                            // the note, by hand, on ruled lines
                            Plain(t.note, { t = t.copy(note = it) }, tr("заметка от руки: телефон, адрес, мысль…", "a note by hand: a phone, an address, a thought…"), T.hand.copy(color = C.blue),
                                Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp).ruled(28.dp, (-4).dp))
                            // notes that aren't tasks, pinned to this one (#42)
                            if (old != null) Memos(b, old.folderId, old.id)
                            Spacer(Modifier.height(14.dp))
                            // the questions about the task, one per line, each answered in plain words (or «не задано»)
                            val worked = if (old != null) b.spentOn(old) else 0
                            var more by remember { mutableStateOf(false) }
                            val extra = buildList {
                                add(Triple("ctx", t.context.isNotEmpty(), "ctx"))
                                add(Triple("wait", t.waitFor.isNotBlank(), "wait"))
                                add(Triple("repeat", t.repeat.isNotEmpty(), "repeat"))
                                if (items.isEmpty()) add(Triple("items", false, "items"))
                                // with no tags anywhere yet, the tags line waits under «Ещё»
                                if (b.knownTags.isEmpty() && t.tags.isBlank()) add(Triple("tags", false, "tags"))
                            }
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.card2)) {
                                Ask("ic_calendar", tr("Когда", "When"), whenText(b, t).replaceFirstChar { it.uppercase() }, t.day > 0 || t.deadline > 0 || t.shelf > 0 || t.someday, C.stamp,
                                    tr("Без даты – выбрать день", "No date – pick a day")) { sheet = "when" }
                                // the day set past the due date (#53)
                                if (t.open && t.deadline > 0 && t.day > t.deadline) Text(tr("День позже срока – поправить", "The day is past the due date – fix it"), style = T.smallB.copy(color = C.bad),
                                    modifier = Modifier.fillMaxWidth().tap { sheet = "when" }.padding(start = 64.dp, end = 12.dp, bottom = 10.dp))
                                if (!t.trip) Ask(Tray.of(t).prop, tr("Насколько важно", "How important"), trayPlain(Tray.of(t)), t.urgent || t.important,
                                    when (Tray.of(t)) { Tray.HOT -> C.bad; Tray.MAIN -> C.gold; Tray.PASS -> C.blue; else -> C.mute }, trayPlain(Tray.BIN)) { sheet = "tray" }
                                // the steps' own minutes add up (#27): the task takes at least their sum
                                val stepSum = stepMins.values.sum()
                                val eff = if (t.estimate > 0) maxOf(t.estimate, stepSum) else stepSum
                                Ask("ic_hourglass", tr("Сколько займёт", "How long"), if (eff > 0) "≈ " + mins(eff) + (if (stepSum > 0 && stepSum >= t.estimate) tr(" – по пунктам", " – the steps added up") else "") else "",
                                    eff > 0, C.acc, tr("Не знаю – прикинуть", "Not sure – guess")) { sheet = "est" }
                                // tags: in sight once any are in use; the folder's come by themselves
                                if (b.knownTags.isNotEmpty() || t.tags.isNotBlank() || more) {
                                    val inherited = b.folderById[t.folderId]?.tagList.orEmpty().filter { f -> t.tagList.none { it.equals(f, true) } }
                                    Ask("ic_clip", tr("Теги", "Tags"), (t.tagList.map { "#$it" } + inherited.map { "#$it" }).joinToString("  "),
                                        t.tags.isNotBlank() || inherited.isNotEmpty(), C.acc, tr("Без тегов – добавить", "No tags – add")) { sheet = "tags" }
                                }
                                if (t.day > 0) Ask("ic_bell", tr("Напомнить", "Remind"), remindText(b, t, c).replaceFirstChar { it.uppercase() }, t.remind > 0, C.gold,
                                    tr("Не напоминать", "No reminder")) { sheet = "remind" }
                                extra.filter { it.second || more }.forEach { (k, on, _) ->
                                    when (k) {
                                        "ctx" -> Ask(t.contexts.firstNotNullOfOrNull { contextIcon(it) } ?: "ic_phone", tr("Где или как делать", "Where or how"), Contexts.titles(t.context).replaceFirstChar { it.uppercase() }, on, C.acc,
                                            tr("Где угодно", "Anywhere")) { sheet = "ctx" }
                                        "tags" -> {}
                                        "wait" -> {
                                            Ask("ic_envelope", tr("Жду ответа от", "Waiting for"), t.waitFor, on, C.blue, tr("Ни от кого", "Nobody")) { sheet = "wait" }
                                            // the answer ticked off right here, and when to ask about it (#52)
                                            if (on) Row(Modifier.fillMaxWidth().tap { t = if (t.answered > 0) t.copy(answered = 0) else t.copy(answered = b.today, nudge = 0) }
                                                .padding(start = 64.dp, end = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.size(22.dp).clip(RoundedCornerShape(4.dp)).border(1.5.dp, C.frame, RoundedCornerShape(4.dp)).background(if (t.answered > 0) C.accSoft else Color.Transparent),
                                                    contentAlignment = Alignment.Center) { if (t.answered > 0) Icon(Icons.CHECK, C.acc, 16.dp) }
                                                Text(tr("Ответ получен", "Answered") + (if (t.answered > 0) " " + stepDay(b, t.answered) else ""), style = T.smallB, modifier = Modifier.weight(1f).padding(start = 8.dp))
                                                if (t.nudge > 0) Text(tr("спросить ", "ask ") + stepDay(b, dayOf(t.nudge)), style = T.smallB.copy(color = if (dayOf(t.nudge) <= b.today) C.bad else C.mute))
                                            }
                                        }
                                        "repeat" -> {
                                            Ask("ic_scroll", tr("Повторять", "Repeat"), repeatName(t.repeat).replaceFirstChar { it.uppercase() }, on, C.acc, tr("Не повторять", "Once")) { sheet = "repeat" }
                                            // this one time called off, the rest go on (#48)
                                            val next = if (on && old != null && t.open) remember(t) { app.deskling.domain.Moves.next(t, b.today, 0, b.today, b.r::works) } else null
                                            if (next != null) Text(tr("Пропустить, следующий раз – ", "Skip it, next time – ") + fmtDayShort(if (next.day > 0) next.day else next.deadline), style = T.smallB.copy(color = C.acc),
                                                modifier = Modifier.fillMaxWidth().tap { val r = commit(); c.write { skipOnce(r.copy(id = old!!.id)) }; nav.pop() }.padding(start = 64.dp, end = 12.dp, bottom = 10.dp))
                                            val off = t.skipped.filter { it >= b.today }.sorted()
                                            if (off.isNotEmpty()) Text(tr("Не будет: ", "Off: ") + off.joinToString(", ") { fmtDayShort(it) } + tr(" · вернуть", " · bring back"), style = T.smallB.copy(color = C.mute),
                                                modifier = Modifier.fillMaxWidth().tap { t = t.copy(skips = "") }.padding(start = 64.dp, end = 12.dp, bottom = 10.dp))
                                        }
                                        "items" -> Ask("prop_letter", if (t.trip) tr("Что взять с собой", "To pack") else tr("Пункты", "Checklist"), "", false, C.acc,
                                            tr("Разбить на шаги", "Break into steps")) { sheet = "items" }
                                    }
                                }
                                // off the clock (#34): an evening talk or a weekend lecture – no overtime, no «left» at closing
                                if (t.off || more || (t.time >= 0 && (t.time >= b.r.close || t.time < b.r.open)) || (t.day > 0 && !b.workday(t.day)))
                                    Ask("prop_candle", tr("Вне рабочего времени", "Off the clock"), tr("Да – не переработка", "Yes – not overtime"), t.off, C.blue,
                                        tr("Отметить, если это вечером или в выходной", "Mark it if it's in the evening or on a day off")) { t = t.copy(off = !t.off); touched = true }
                                // the hardest task of the day, said plainly
                                if (old != null && t.open) {
                                    val isFrog = old.frog == b.today && old.frogStep.isEmpty()
                                    Ask("ic_frog", tr("Трудное дело дня", "Hardest task of the day"), tr("Да – с него начнём утро", "Yes – we start the day with it"), isFrog, C.ok,
                                        tr("Отметить, если оно самое неприятное", "Mark it if it's the one you dread")) {
                                        val r = commit(); c.write { saveTask(r); setFrog(if (isFrog) null else r.copy(id = old.id)); say(if (isFrog) tr("Больше не трудное дело дня", "No longer the hardest task") else tr("Трудное дело дня – начни с него", "The hardest task – start with it")) }
                                    }
                                }
                                if (worked > 0) Ask("prop_hourglass", tr("Уже потрачено", "Time logged"), app.deskling.ui.time.hrs(worked), true, C.blue, "") { back(); nav.stack.clear(); nav.tab = 2 }
                                val hidden = extra.count { !it.second }
                                if (hidden > 0) Text(if (more) tr("Свернуть ▴", "Less ▴") else tr("Ещё: ", "More: ") + extra.filter { !it.second }.joinToString(", ") { when (it.first) {
                                    "ctx" -> tr("где делать", "where"); "wait" -> tr("жду ответа", "waiting"); "tags" -> tr("теги", "tags"); "repeat" -> tr("повтор", "repeat"); else -> tr("пункты", "checklist") } } + " ▾",
                                    style = T.smallB.copy(color = C.acc), modifier = Modifier.fillMaxWidth().tap { more = !more }.padding(horizontal = 14.dp, vertical = 12.dp))
                            }
                            // the checklist right on the card
                            if (items.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                Text(if (t.trip) tr("Взять с собой", "To pack") else tr("Пункты", "Checklist"), style = T.smallB.copy(color = C.mute), modifier = Modifier.tap { sheet = "items" })
                                items.forEachIndexed { i, (txt, on) ->
                                    Row(Modifier.fillMaxWidth().tap { items[i] = txt to !on }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(22.dp).clip(CircleShape).then(if (on) Modifier.background(C.stamp) else Modifier.border(1.5.dp, C.ink.copy(alpha = .3f), CircleShape)), contentAlignment = Alignment.Center) {
                                            if (on) Icon(Icons.CHECK, Color.White, 14.dp)
                                        }
                                        Text(txt, style = T.body.copy(color = if (on) C.mute else C.ink), modifier = Modifier.weight(1f).padding(start = 10.dp))
                                        stepMins[txt]?.let { m -> Text("≈" + minsShort(m) + if (stepDays[txt] != null || stepBys[txt] != null) " · " else "", style = T.small.copy(color = C.mute)) }
                                        stepDays[txt]?.let { d -> Text(stepDay(b, d) + if (stepBys[txt] != null) " · " else "", style = T.smallB.copy(color = if (!on && d < b.today) C.bad else if (d == b.today) C.acc else C.mute)) }
                                        stepBys[txt]?.let { d -> Text(tr("до ", "by ") + stepDay(b, d), style = T.smallB.copy(color = if (!on && d - b.today <= 1) C.bad else C.mute)) }
                                    }
                                }
                                Text(tr("+ ещё пункт", "+ another item"), style = T.smallB.copy(color = C.mute), modifier = Modifier.tap { sheet = "items" }.padding(vertical = 4.dp))
                            }
                        }
                        // the red impression «ИСПОЛНЕНО» on a done card (or while being stamped)
                        val p = if (!t.open) 1f else press.value
                        if (p > 0f) Column(Modifier.align(Alignment.Center).rotate(-12f).scale(1.8f - .8f * p).alpha(p * .9f)
                            .border(3.dp, C.stamp, RoundedCornerShape(6.dp)).padding(3.dp).border(1.dp, C.stamp, RoundedCornerShape(4.dp)).padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("ИСПОЛНЕНО", "DONE"), style = T.h2.copy(color = C.stamp, letterSpacing = androidx.compose.ui.unit.TextUnit(3f, androidx.compose.ui.unit.TextUnitType.Sp)))
                            Text(fmtDayShort(old?.doneDay?.takeIf { it > 0 } ?: b.today), style = T.smallB.copy(color = C.stamp))
                        }
                    }
                }
                // the clerk, looking over the card's edge
                Creature(clerkOf(b, t), if (!t.open || press.value > .3f) 4 else if (b.overdue(t)) 1 else 3, 112.dp, Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = 2.dp), shiny = clerkShiny(b, t))
            }
            Spacer(Modifier.height(16.dp))
        }
        // the stamp at the bottom
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (old == null) Column(Modifier.fillMaxWidth()) {
                Btn(tr("Записать", "Save"), Modifier.fillMaxWidth(), enabled = t.title.isNotBlank()) { saveNew(false) }
                if (t.title.isNotBlank()) Text(tr("Записать и добавить ещё одно", "Save and add another"), style = T.smallB.copy(color = C.acc), textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).tap { saveNew(true) })
            }
            else if (t.open) {
                // the stopwatch: start counting time on this task, or stop it
                val mine = b.runningFor(old)
                Column(Modifier.padding(end = 10.dp).size(56.dp).clip(RoundedCornerShape(14.dp)).background(if (mine) tint.copy(alpha = .18f) else C.card).tap {
                    if (mine) c.write { stopTimer() } else { val r = commit(); c.write { saveTask(r); startTimer(r.copy(id = old.id)); say(tr("Засекаю: ", "Timing: ") + r.title) } }
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (mine) {
                        val now = app.deskling.ui.time.rememberNow()
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(C.stamp))
                        Text(app.deskling.ui.time.clock(now - b.running!!.start).removePrefix("0:"), style = T.tiny.copy(color = C.ink, fontFamily = app.deskling.ui.theme.Mono), modifier = Modifier.padding(top = 3.dp))
                    } else {
                        Text("▶", style = T.h3.copy(color = C.ok))
                        Text(tr("засечь", "time"), style = T.tiny)
                    }
                }
                if (dirty()) Row(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp)).background(C.ok).tap {
                    val r = commit(); c.write { saveTask(r); say(tr("Сохранено", "Saved")) }; nav.pop()
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Text(tr("Сохранить", "Save"), style = T.btn.copy(color = Color.White))
                } else Row(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp)).background(C.stamp).tap {
                    scope.launch {
                        press.animateTo(1f, androidx.compose.animation.core.tween(280))
                        val r = commit(); c.write { val s = saveTask(r); done(s, tr("Исполнено: ", "Done: ") + s.title) }
                        kotlinx.coroutines.delay(650); nav.pop()
                    }
                }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Pic("prop_stamper", 40.dp)
                    Text(tr("Исполнено", "Done"), style = T.btn.copy(color = Color.White), modifier = Modifier.padding(start = 8.dp))
                }
            } else Ghost(tr("Вернуть в работу", "Reopen"), Modifier.fillMaxWidth()) { val r = commit(); c.write { reopen(r) }; nav.pop() }
        }
        // forgot to tick it the day it was done (#12): stamp it with that day
        if (old != null && (!old.open || dayOf(old.created) < b.today)) Text(
            if (old.open) tr("Сделано раньше? Отметить другим днём…", "Done earlier? Stamp it with another day…")
            else tr("Исполнено ${doneLabel(b, old.doneDay)} · другой день…", "Done ${doneLabel(b, old.doneDay)} · another day…"),
            style = T.smallB.copy(color = C.mute), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp).clip(RoundedCornerShape(10.dp)).tap { sheet = "doneday" }.padding(vertical = 12.dp))
    }

    when (sheet) {
        "doneday" -> if (old != null) Sheet({ sheet = null }) {
            Text(tr("Когда сделано?", "When was it done?"), style = T.title)
            Text(tr("Дело попадёт в отчёт того дня, а не сегодняшнего.", "It goes into that day's record, not today's."), style = T.small)
            val first = maxOf(minOf(dayOf(old.created), if (old.doneDay > 0) old.doneDay else b.today), b.today - 13)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (b.today downTo first).forEach { d ->
                    Pill(doneLabel(b, d), !old.open && old.doneDay == d) {
                        sheet = null
                        if (old.open) { val r = commit(); c.write { val s = saveTask(r); done(s, tr("Исполнено ${doneLabel(b, d)}: ", "Done ${doneLabel(b, d)}: ") + s.title, d) }; nav.pop() }
                        else c.write { doneOn(old, d) }
                    }
                }
            }
        }
        "when" -> Sheet({ sheet = null }) { WhenSheet(b, t, mode, onChange = { t = it; auto = false }, onDelegate = { sheet = "wait" }) { sheet = null } }
        "tags" -> Sheet({ sheet = null }) {
            TagsSheet(b, t) { v -> t = t.copy(tags = v); picked = v }
            Btn(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(top = 14.dp)) { sheet = null }
        }
        "folder" -> Sheet({ sheet = null }) {
            Text(tr("Папка", "Folder"), style = T.title); Spacer(Modifier.height(8.dp))
            FolderList(b, t.folderId) { t = t.copy(folderId = it); sheet = null }
            Ghost(tr("+ Новая папка", "+ New folder"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) { sheet = null; nav.push(Screen.FolderEdit()) }
        }
        "tray" -> Sheet({ sheet = null }) {
            Text(tr("Насколько важно?", "How important?"), style = T.title)
            Text(tr("От этого зависит, что делать первым.", "This decides what comes first."), style = T.small)
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Tray.HOT to (true to true), Tray.MAIN to (false to true), Tray.PASS to (true to false), Tray.BIN to (false to false)).forEach { (tr0, f) ->
                    val on = Tray.of(t) == tr0
                    Row(Modifier.fillMaxWidth().card(color = if (on) C.accSoft else null).tap { t = t.copy(urgent = f.first, important = f.second); sheet = null }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Pic(tr0.prop, 44.dp)
                        Column(Modifier.padding(start = 10.dp)) { Text(trayPlain(tr0), style = T.bodyB); Text(trayHint(tr0), style = T.small) }
                    }
                }
            }
        }
        "est" -> Sheet({ sheet = null }) {
            Text(tr("Сколько займёт?", "How long will it take?"), style = T.title)
            Text(tr("Это нужно Табелю: так видно, влезает ли день.", "The timesheet needs it to see whether the day fits."), style = T.small)
            val stepSum = stepMins.values.sum()
            if (stepSum > 0) Text(tr("Пункты вместе: ${mins(stepSum)}. Меньше суммы пунктов дело не займёт – её и посчитаю, если оценка меньше.",
                "The steps together: ${mins(stepSum)}. The task can't take less – I'll count their sum if the estimate is smaller."), style = T.small.copy(color = C.acc), modifier = Modifier.padding(top = 4.dp))
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EstTile(0, if (stepSum > 0) tr("по пунктам", "by the steps") else tr("не знаю", "not sure"), t.estimate == 0) { t = t.copy(estimate = 0); sheet = null }
                ESTIMATES.forEach { m -> EstTile(m, minsShort(m), t.estimate == m) { t = t.copy(estimate = m); sheet = null } }
            }
        }
        "ctx" -> Sheet({ sheet = null }) {
            Text(tr("Где или как", "Where or how"), style = T.title)
            Text(tr("По этим меткам в «Делах» можно отобрать, например, все звонки. Можно выбрать несколько.", "In «Tasks» these let you pick out, say, all the calls. Pick as many as fit."), style = T.small)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("неважно", "anywhere"), t.context.isEmpty()) { t = t.copy(context = ""); sheet = null }
                (Contexts.std + b.s.contexts).distinct().forEach { k -> Pill(Contexts.title(k), k in t.contexts, icon = contextIcon(k) ?: "ic_desk") {
                    t = t.copy(context = (if (k in t.contexts) t.contexts - k else t.contexts + k).joinToString(",")) } }
            }
            Btn(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(top = 14.dp)) { sheet = null }
        }
        "wait" -> Sheet({ sheet = null }) {
            // several people (#29): a task in parts may wait for different people's answers
            val people = remember { mutableStateListOf<String>().apply { addAll(t.people) } }
            var w by remember { mutableStateOf("") }
            fun add() { app.deskling.data.peopleOf(w).forEach { p -> if (people.none { it.equals(p, true) }) people += p }; w = "" }
            Text(tr("Поручено или жду ответа", "Handed off or waiting"), style = T.title)
            Text(tr("Кому поручил{|а} это дело или чей ответ ждёшь – можно нескольких, например по разным пунктам. Напомню на пятничной планёрке.",
                "Who you handed it to, or whose answers you wait for – several if need be, say for different steps. I will bring it up on Friday.").let { app.deskling.domain.Say.g(it) }, style = T.small)
            if (people.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                people.toList().forEach { p -> Pill("$p  ×", true, C.blue) { people.remove(p) } }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(w, { w = it }, if (people.isEmpty()) tr("От кого: Петров, бухгалтерия…", "Who: Peters, accounts…") else tr("Ещё кто-то?", "Anyone else?"), Modifier.weight(1f),
                    autoFocus = people.isEmpty(), onDone = { add() })
                Btn("+", Modifier.padding(start = 8.dp), enabled = w.isNotBlank(), small = true) { add() }
            }
            val known = b.tasks.flatMap { it.people }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
                .filter { k -> people.none { it.equals(k, true) } }.take(8)
            if (known.isNotEmpty()) FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                known.forEach { k -> Pill("+ $k", false) { people += k } }
            }
            // a day to ask about it, if there's no answer by then (#52)
            var ask by remember { mutableStateOf(if (t.nudge > 0) dayOf(t.nudge) else 0L) }
            var askPick by remember { mutableStateOf(false) }
            if (people.isNotEmpty() || w.isNotBlank()) {
                Text(tr("Если не ответят, напомнить", "If there's no answer, remind me"), style = T.smallB.copy(color = C.mute), modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val std = listOf(1L to tr("завтра", "tomorrow"), 3L to tr("через 3 дня", "in 3 days"), 7L to tr("через неделю", "in a week"))
                    Pill(tr("не надо", "no need"), ask == 0L, C.mute) { ask = 0 }
                    std.forEach { (n, label) -> Pill(label, ask == b.today + n, C.gold) { ask = b.today + n } }
                    Pill(if (ask > 0 && std.none { ask == b.today + it.first }) fmtDayShort(ask) else tr("другой день…", "another day…"), ask > 0 && std.none { ask == b.today + it.first }, C.gold, icon = "ic_calendar") { askPick = true }
                }
            }
            if (askPick) DatePick(b, if (ask > 0) ask else b.today + 1) { d -> askPick = false; if (d != null) ask = maxOf(d, b.today + 1) }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(tr("Готово", "Done"), Modifier.weight(1f)) {
                    add()
                    // someone new to wait for, or a new day to ask: the answer that came before doesn't count
                    val again = people.any { p -> t.people.none { it.equals(p, true) } } || ask > 0
                    t = t.copy(waitFor = people.joinToString(", "), nudge = if (people.isEmpty() || ask == 0L) 0 else c.at(ask, b.r.open), answered = if (people.isEmpty() || again) 0 else t.answered)
                    sheet = null
                }
                if (t.waitFor.isNotEmpty()) Ghost(tr("Не жду", "Not waiting"), Modifier.weight(1f), small = true) { t = t.copy(waitFor = "", nudge = 0, answered = 0); sheet = null }
            }
        }
        "remind" -> Sheet({ sheet = null }) {
            Text(tr("Напомнить", "Remind"), style = T.title)
            val at = if (t.time >= 0) c.at(t.day, t.time) else c.at(t.day, b.r.open)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("не напоминать", "no"), t.remind == 0L, C.mute) { t = t.copy(remind = 0); sheet = null }
                Pill(if (t.time >= 0) tr("в ${hm(t.time)}", "at ${hm(t.time)}") else tr("утром в ${hm(b.r.open)}", "at ${hm(b.r.open)}"), t.remind == at) { t = t.copy(remind = at); sheet = null }
                if (t.time >= 0) {
                    Pill(tr("за 15 мин", "15 min before"), t.remind == at - 900_000L) { t = t.copy(remind = at - 900_000L); sheet = null }
                    Pill(tr("за час", "an hour before"), t.remind == at - 3_600_000L) { t = t.copy(remind = at - 3_600_000L); sheet = null }
                }
                Pill(tr("накануне вечером", "the evening before"), t.remind == c.at(t.day - 1, 19 * 60)) { t = t.copy(remind = c.at(t.day - 1, 19 * 60)); sheet = null }
            }
            if (t.day > 0) Ghost(tr("Добавить в календарь телефона", "Add to the phone calendar"), Modifier.fillMaxWidth().padding(top = 14.dp), small = true) {
                val st = if (t.time >= 0) c.at(t.day, t.time) else c.at(t.day, 0)
                runCatching { ctx.startActivity(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, t.title)
                    .putExtra(CalendarContract.Events.DESCRIPTION, t.note).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, st)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, st + (if (t.estimate > 0) t.estimate else 60) * 60_000L).putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, t.time < 0)) }
            }
        }
        "repeat" -> Sheet({ sheet = null }) {
            // any rule (#9); a repeat needs a day to count from: a task with no date starts on the rule's first day from today
            RepeatSheet(b, t.repeat, if (t.day > 0) t.day else b.today) { r ->
                val dated = t.day > 0 || t.deadline > 0
                t = when {
                    r.isEmpty() -> t.copy(repeat = r, skips = "")
                    !dated -> t.copy(repeat = r, day = app.deskling.domain.Repeat.firstFrom(r, b.today, b.r::works), inbox = false, shelf = 0, someday = false)
                    // a rule tied to dates moves the day onto it («15-го», «по пн и ср», «в последний рабочий день»)
                    t.day > 0 -> t.copy(repeat = r, day = app.deskling.domain.Repeat.firstFrom(r, t.day, b.r::works))
                    else -> t.copy(repeat = r)
                }
                sheet = null
            }
        }
        "items" -> Sheet({ sheet = null }) {
            var newItem by remember { mutableStateOf("") }
            Text(if (t.trip) tr("Собрать в дорогу", "To pack") else tr("Пункты", "Checklist"), style = T.title)
            // the steps; the handle on the right drags one up or down
            var dragging by remember { mutableStateOf(-1) }
            var dy by remember { mutableStateOf(0f) }
            var rowH by remember { mutableStateOf(1f) }
            items.forEachIndexed { i, (s, on) ->
                val lifted = i == dragging
                Row(Modifier.fillMaxWidth().onSizeChanged { rowH = it.height.toFloat().coerceAtLeast(1f) }
                    .offset { IntOffset(0, if (lifted) dy.roundToInt() else 0) }.zIndex(if (lifted) 1f else 0f)
                    .clip(RoundedCornerShape(8.dp)).background(if (lifted) C.card2 else Color.Transparent)
                    .tap { items[i] = s to !on }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(4.dp)).border(1.5.dp, C.frame, RoundedCornerShape(4.dp)).background(if (on) C.accSoft else Color.Transparent), contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.CHECK, C.acc, 16.dp)
                    }
                    Text(s, style = T.body.copy(color = if (on) C.mute else C.ink), modifier = Modifier.weight(1f).padding(start = 10.dp))
                    // the step's own day (#10) and its own due date (#40)
                    val sd = stepDays[s]; val sb = stepBys[s]
                    Text(listOfNotNull(sd?.let { stepDay(b, it) }, sb?.let { tr("до ", "by ") + stepDay(b, it) }).joinToString(" · ").ifEmpty { tr("день", "day") },
                        style = T.smallB.copy(color = if (sb != null && !on && sb - b.today <= 1) C.bad else if (sd != null || sb != null) C.acc else C.mute), maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (sd != null || sb != null) C.accSoft else Color.Transparent).tap { dayFor = s }.padding(horizontal = 8.dp, vertical = 4.dp))
                    // how long the step takes (#21)
                    val sm = stepMins[s]
                    Text(if (sm != null) minsShort(sm) else "≈", style = T.smallB.copy(color = if (sm != null) C.acc else C.mute),
                        modifier = Modifier.padding(start = 4.dp).clip(RoundedCornerShape(8.dp)).background(if (sm != null) C.accSoft else Color.Transparent).tap { minFor = s }.padding(horizontal = 8.dp, vertical = 4.dp))
                    Box(Modifier.size(30.dp).tap { stepDays.remove(s); stepMins.remove(s); stepBys.remove(s); items.removeAt(i); whenBySteps() }, contentAlignment = Alignment.Center) { Icon(Icons.CLOSE, C.mute, 14.dp) }
                    if (items.size > 1) Box(Modifier.size(36.dp).pointerInput(Unit) {
                        detectDragGestures(onDragStart = { dragging = i; dy = 0f }, onDragEnd = { dragging = -1; dy = 0f }, onDragCancel = { dragging = -1; dy = 0f }) { ch, d ->
                            ch.consume()
                            dy += d.y
                            val cur = dragging
                            if (cur < 0) return@detectDragGestures
                            if (dy > rowH / 2 && cur < items.lastIndex) { items.add(cur + 1, items.removeAt(cur)); dragging = cur + 1; dy -= rowH }
                            else if (dy < -rowH / 2 && cur > 0) { items.add(cur - 1, items.removeAt(cur)); dragging = cur - 1; dy += rowH }
                        }
                    }, contentAlignment = Alignment.Center) { Text("\u2261", style = T.h2.copy(color = C.mute)) }
                }
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(newItem, { newItem = it }, if (t.trip) tr("Паспорт, зарядка, костюм…", "Passport, charger, suit…") else tr("Новый пункт", "A new item"), Modifier.weight(1f), autoFocus = items.isEmpty(),
                    onDone = { if (newItem.isNotBlank()) { items.add(newItem.trim() to false); newItem = "" } })
                Box(Modifier.padding(start = 6.dp).size(42.dp).clip(CircleShape).background(C.accSoft).tap { if (newItem.isNotBlank()) { items.add(newItem.trim() to false); newItem = "" } },
                    contentAlignment = Alignment.Center) { Icon(Icons.PLUS, C.acc, 20.dp) }
            }
            // all the steps left moved on at once (#49); their own due dates go with them, the task's stays and says so if it is passed
            val laid = items.filter { !it.second && (stepDays[it.first] != null || stepBys[it.first] != null) }.map { it.first }.distinct()
            if (laid.isNotEmpty()) {
                Text(tr("Сдвинуть все этапы", "Move all the steps"), style = T.smallB.copy(color = C.mute), modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to tr("+1 день", "+1 day"), 2 to tr("+2 дня", "+2 days"), 7 to tr("+ неделя", "+ a week")).forEach { (n, label) ->
                        Pill(label, false, icon = "ic_calendar") {
                            val before = firstStep()
                            laid.forEach { s -> listOf(stepDays, stepBys).forEach { m -> m[s]?.let { d -> m[s] = app.deskling.domain.Moves.shift(d, n, b.r::works) } } }
                            // the task that begins with its first step begins later too
                            if (before > 0 && t.day == before) t = t.copy(day = firstStep())
                        }
                    }
                }
                Text(tr("Сделанные остаются на месте. Рабочий день переносится на рабочий.", "Done ones stay. A working day moves to a working day."), style = T.tiny, modifier = Modifier.padding(top = 4.dp))
                val last = laid.mapNotNull { stepDays[it] }.maxOrNull() ?: 0
                if (t.deadline in 1 until last) Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(C.bad.copy(alpha = .08f)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Этапы вышли за срок дела – ${whole(t.deadline)}.", "The steps run past the due date, ${whole(t.deadline)}."), style = T.small.copy(color = C.ink), modifier = Modifier.weight(1f).padding(end = 8.dp))
                    Pill(tr("срок на ", "due on ") + fmtDayShort(last), false, C.bad) { t = t.copy(deadline = last) }
                }
            }
            // the steps over the days up to the due date (#10)
            if (items.count { !it.second } > 1) {
                if (t.deadline > 0) Ghost(tr("Разложить по дням до срока (${fmtDayShort(t.deadline)})", "Spread over the days till ${fmtDayShort(t.deadline)}"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) {
                    val from = if (t.day in b.today..t.deadline) t.day else b.today
                    val open = items.filter { !it.second }.map { it.first }
                    app.deskling.domain.Spread.days(open.size, from, t.deadline, b.r::works).forEachIndexed { k, d -> stepDays[open[k]] = d }
                    c.say(tr("Шаги разложены по дням – каждый появится в «Сегодня» в свой день", "Steps spread over the days – each shows in «Today» on its day"))
                }
                else Text(tr("Задайте срок в «Когда» – и шаги можно будет разложить по дням до него.", "Set a due date in «When» to spread the steps over the days up to it."),
                    style = T.small, modifier = Modifier.padding(top = 8.dp))
            }
            // how the task's time is shared out (#21)
            if (items.isNotEmpty()) Text(tr("«≈» – сколько займёт шаг. Табель считает в каждый день только шаги этого дня; шагам без времени – поровну из оставшегося времени дела.",
                "«≈» – how long a step takes. The timesheet counts only each day's own steps; steps with no time share what's left of the task's time."),
                style = T.tiny, modifier = Modifier.padding(top = 8.dp))
            ReadyLists(b, items.map { it.first } + listOfNotNull(newItem.trim().ifEmpty { null }), onPut = { l -> items.addAll(l.items.filter { x -> items.none { it.first.equals(x, true) } }.map { it to false }) })
            if (t.trip && items.isEmpty()) Text(tr("Взять стандартный список", "Use the standard list"), style = T.smallB.copy(color = C.acc), modifier = Modifier.padding(top = 8.dp).tap {
                items.addAll((if (Lang.ru) listOf("Паспорт", "Билеты", "Зарядка", "Ноутбук", "Документы для встречи", "Смена одежды") else
                    listOf("Passport", "Tickets", "Charger", "Laptop", "Papers for the meeting", "A change of clothes")).map { it to false })
            })
            Btn(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(top = 14.dp)) { if (newItem.isNotBlank()) items.add(newItem.trim() to false); sheet = null }
        }
    }
    dayFor?.let { s ->
        // «Когда» – the day to do the step; «Срок» – the day it must be done by (#40)
        var due by remember(s) { mutableStateOf(false) }
        val map = if (due) stepBys else stepDays
        var month by remember(s, due) { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(map[s] ?: b.today))) }
        Popup({ dayFor = null }) {
            Text(tr("Шаг", "The step"), style = T.h3)
            Text("«$s»", style = T.small, modifier = Modifier.padding(bottom = 8.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(C.card2).padding(3.dp)) {
                listOf(false to tr("Когда делать", "When to do"), true to tr("Срок", "Due by")).forEach { (k, label) ->
                    Text(label + ((if (k) stepBys[s] else stepDays[s])?.let { " · " + stepDay(b, it) } ?: ""), style = T.smallB.copy(color = if (due == k) C.ink else C.mute),
                        textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (due == k) C.card else Color.Transparent)
                            .tap { due = k }.padding(vertical = 8.dp))
                }
            }
            Text(if (due) tr("Если шаг нужно закончить раньше самого дела. Опоздает шаг – дело тоже станет просроченным.", "When the step must be finished before the task itself. A late step makes the task late too.")
                else tr("В этот день шаг появится в «Сегодня».", "On this day the step shows in «Today»."), style = T.tiny, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(CircleShape).tap { month = month.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 18.dp) }
                Text(monthName(month.monthValue).replaceFirstChar { it.uppercase() } + " ${month.year}", style = T.bodyB, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Box(Modifier.size(38.dp).clip(CircleShape).tap { month = month.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.NEXT, C.ink, 18.dp) }
            }
            MonthGrid(b, month, map[s] ?: 0L) { d -> map[s] = d; whenBySteps(); dayFor = null }
            Ghost(if (due) tr("Без срока", "No due date") else tr("Без дня", "No day"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) { map.remove(s); whenBySteps(); dayFor = null }
        }
    }
    minFor?.let { s ->
        Popup({ minFor = null }) {
            Text(tr("Сколько займёт шаг", "How long the step takes"), style = T.h3)
            Text("«$s»", style = T.small, modifier = Modifier.padding(bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EstTile(0, tr("поровну", "a share"), stepMins[s] == null) { stepMins.remove(s); minFor = null }
                listOf(5, 10, 15, 30, 45, 60, 90, 120, 180, 240).forEach { m -> EstTile(m, minsShort(m), stepMins[s] == m) { stepMins[s] = m; minFor = null } }
            }
        }
    }
    if (del && old != null) Popup({ del = false }) {
        Text(tr("Убрать дело?", "Remove the task?"), style = T.h2)
        Text(tr("«В корзину» – дело просто больше не нужно, оно посчитается разобранным. «Удалить совсем» – его не будет нигде.",
            "«Basket» – it's just not needed and counts as sorted. «Delete for good» – it's gone everywhere."), style = T.body, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(14.dp))
        Btn(tr("В корзину", "To the basket"), Modifier.fillMaxWidth()) { del = false; c.write { drop(old) }; nav.pop() }
        Ghost(tr("Удалить совсем", "Delete for good"), Modifier.fillMaxWidth().padding(top = 8.dp), color = C.bad) { del = false; c.write { deleteTask(old) }; nav.pop() }
    }
}

/** The day a task was done: «сегодня», «вчера», «пт 27 ноя». */
private fun doneLabel(b: Book, d: Long): String = when (d - b.today) {
    0L -> tr("сегодня", "today"); -1L -> tr("вчера", "yesterday")
    else -> dayShort(java.time.LocalDate.ofEpochDay(d).dayOfWeek.value - 1) + " " + fmtDayShort(d)
}

/** A short date that doesn't break over two lines. */
private fun whole(d: Long) = fmtDayShort(d).replace(' ', '\u00a0')

/** A step's day, short: «сегодня», «завтра», «пн 30.11». */
fun stepDay(b: Book, d: Long): String = when (d - b.today) {
    0L -> tr("сегодня", "today"); 1L -> tr("завтра", "tomorrow"); -1L -> tr("вчера", "yesterday"); else -> fmtDayShort(d)
}

private fun folderIdFrom(b: Book, tag: String?): Long = if (tag.isNullOrBlank()) 0 else (b.folders.firstOrNull { it.closed == 0L && it.title.startsWith(tag, true) }
    ?: b.folders.firstOrNull { it.closed == 0L && it.title.contains(tag, true) })?.id ?: 0

/** Task(...) with the folder from the line's #tag when the screen didn't bring one. */
private fun Task(title: String, created: Long, folderId: Long, day: Long, time: Int, deadline: Long, shelf: Long, someday: Boolean, urgent: Boolean, important: Boolean,
                 context: String, estimate: Int, waitFor: String, kind: Int, until: Long, repeat: String, inbox: Boolean, tagged: Long) =
    app.deskling.data.Task(title = title, created = created, folderId = if (folderId > 0) folderId else tagged, day = day, time = time, deadline = deadline, shelf = shelf,
        someday = someday, urgent = urgent, important = important, context = context, estimate = estimate, waitFor = waitFor, kind = kind, until = until, repeat = repeat, inbox = inbox)

/** «пт 27 ноября, 15:00», «до 15 декабря», «отложено до марта», «когда-нибудь», «без даты». */
private fun whenText(b: Book, t: Task): String = when {
    t.someday -> tr("когда-нибудь", "someday")
    t.shelf > 0 -> tr("отложено до ", "put off till ") + monthName(LocalDate.ofEpochDay(t.shelf).monthValue, false)
    t.trip && t.day > 0 -> "✈ ${fmtDayShort(t.day)}–${fmtDayShort(maxOf(t.until, t.day))}"
    t.day > 0 -> dayTitle(b, t.day).let { if (t.day - b.today in 0..1) it else it.substringBefore(',') } + (if (t.time >= 0) ", " + hm(t.time) else "") +
        (if (t.deadline > 0) tr(" · срок ", " · due ") + fmtDayShort(t.deadline) else "")
    t.deadline > 0 -> tr("до ", "by ") + fmtDayShort(t.deadline)
    else -> tr("без даты", "no date")
}

private fun remindText(b: Book, t: Task, c: app.deskling.AppContainer): String {
    if (t.remind == 0L) return tr("нет", "no")
    val at = if (t.time >= 0) c.at(t.day, t.time) else c.at(t.day, b.r.open)
    return when (t.remind) {
        at -> if (t.time >= 0) tr("в ${hm(t.time)}", "at ${hm(t.time)}") else tr("утром", "in the morning")
        at - 900_000L -> tr("за 15 минут", "15 min before"); at - 3_600_000L -> tr("за час", "an hour before")
        else -> tr("накануне", "the day before")
    }
}

/** Text written straight onto the card: no box, just a hint until something is written. */
@Composable
private fun Plain(value: String, onChange: (String) -> Unit, hint: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier, autoFocus: Boolean = false) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { focus.requestFocus() } }
    Box(modifier) {
        if (value.isEmpty()) Text(hint, style = style.copy(color = C.mute.copy(alpha = .7f)))
        androidx.compose.foundation.text.BasicTextField(value, onChange, Modifier.fillMaxWidth().focusRequester(focus), textStyle = style,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(C.acc))
    }
}

/** A sticker on the card: a pixel thing and a word on a tint of its colour; faint when nothing is set. */
@Composable
private fun Sticker(icon: String, text: String, on: Boolean, color: Color, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) color.copy(alpha = .12f) else C.card2).tap(onClick).padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Pic(icon, 24.dp, grey = !on)
        Text(text, style = T.smallB.copy(color = if (on) C.ink else C.mute), modifier = Modifier.padding(start = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * One question about the task as a line: a picture, the question small, the answer in bold under it – or, when nothing is set yet,
 * a quiet suggestion of what to do («Без даты – выбрать день»). The whole line is a button.
 */
@Composable
private fun Ask(icon: String, question: String, answer: String, on: Boolean, color: Color, unset: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().tap(onClick).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) color.copy(alpha = .14f) else C.card), contentAlignment = Alignment.Center) { Pic(icon, 28.dp, grey = !on) }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(question, style = T.tiny)
            Text(if (on) answer else unset, style = if (on) T.bodyB else T.body.copy(color = C.mute), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", style = T.h2.copy(color = C.mute))
    }
}

/** What to do with such a task, in a few words. */
fun trayHint(t: Tray) = when (t) {
    Tray.HOT -> tr("сделать первым", "do it first")
    Tray.MAIN -> tr("назначить день и спокойно сделать", "give it a day and do it calmly")
    Tray.PASS -> tr("поручить кому-то или сделать быстро", "hand it off or do it quickly")
    Tray.BIN -> tr("когда будет время – или выбросить", "when there's time – or drop it")
}

/** The Eisenhower tray in plain words. */
fun trayPlain(t: Tray) = when (t) {
    Tray.HOT -> tr("Срочно и важно", "Urgent and important")
    Tray.MAIN -> tr("Важно, но не к спеху", "Important, not urgent")
    Tray.PASS -> tr("Срочно, можно поручить", "Urgent, can hand off")
    Tray.BIN -> tr("Не срочно и не важно", "Neither urgent nor important")
}

/** A small coloured label in the header. */
@Composable
private fun Badge(text: String, color: Color) {
    Text(text, style = T.tiny.copy(color = Color.White, fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)),
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 8.dp, vertical = 3.dp))
}

/** A tile of the form: a small caption, then a picture and a word, all of it a button. */
@Composable
private fun Tile(label: String, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(modifier.height(118.dp).card().tap(onClick).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = T.tiny, modifier = Modifier.fillMaxWidth())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

/** «Когда» as a page of a tear-off calendar: the month on a red band, the day large, the weekday and the time; other kinds as words. */
@Composable
private fun CalPage(b: Book, t: Task) {
    val day = if (t.day > 0) t.day else if (t.deadline > 0) t.deadline else if (t.shelf > 0) t.shelf else 0L
    if (day == 0L || t.someday) {
        Pic("ic_calendar", 46.dp, grey = true)
        Text(if (t.someday) tr("когда-нибудь", "someday") else tr("без даты", "no date"), style = T.smallB.copy(color = C.mute))
        return
    }
    val d = LocalDate.ofEpochDay(day)
    Column(Modifier.size(width = 64.dp, height = 62.dp).clip(RoundedCornerShape(6.dp)).background(Color.White).border(1.dp, C.line, RoundedCornerShape(6.dp)),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(monthShort(d.monthValue), style = T.tiny.copy(color = Color.White), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().background(C.stamp).padding(vertical = 1.dp))
        Text(if (t.shelf > 0 && t.day == 0L) "1" else "${d.dayOfMonth}", style = T.num.copy(color = Color(0xFF1F262B)))
    }
    Text(when {
        t.day == 0L && t.deadline > 0 -> tr("срок, ", "due, ") + dayShort(d.dayOfWeek.value - 1)
        t.day == 0L && t.shelf > 0 -> tr("отложено", "put off")
        t.trip && t.until > t.day -> "${d.dayOfMonth}–${fmtDayShort(t.until)}"
        else -> (if (t.day - b.today in 0..1) dayTitle(b, t.day).lowercase() else dayShort(d.dayOfWeek.value - 1)) + if (t.time >= 0) ", " + hm(t.time) else ""
    }, style = T.smallB, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
}

/** One line of the form: a pixel icon, the label, the value, a chevron. */
@Composable
private fun Line(icon: String, label: String, value: String, last: Boolean = false, lead: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val line = C.line
    Row(Modifier.fillMaxWidth().tap(onClick).drawBehind { if (!last) drawLine(line, Offset(48.dp.toPx(), size.height), Offset(size.width, size.height), 1.dp.toPx()) }
        .padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Ico(icon, 26.dp)
        Text(label, style = T.small, modifier = Modifier.padding(start = 10.dp).size(92.dp, 20.dp))
        if (lead != null) { lead(); Spacer(Modifier.size(4.dp)) }
        Text(value, style = T.bodyB, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start)
        Text("›", style = T.h2.copy(color = C.mute))
    }
}

/** The «Когда» sheet: the five kinds as one wrapping row, then what that kind needs – all of it in sight, no sideways scrolling. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhenSheet(b: Book, t: Task, mode: When, onChange: (Task) -> Unit, onDelegate: () -> Unit = {}, onDone: () -> Unit) {
    var m by remember { mutableStateOf(mode) }
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(listOf(t.day, t.deadline, b.today).first { it > 0 }))) }
    var time by remember { mutableStateOf(false) }
    var until by remember { mutableStateOf(false) }
    Text(tr("Когда", "When"), style = T.title)
    Box(Modifier.padding(top = 10.dp)) { Choices(listOf(When.DAY, When.DEADLINE, When.SHELF, When.SOMEDAY, When.NONE).map { k -> { mod: Modifier ->
        val (icon, s, sub) = when (k) {
            When.DAY -> Triple("ic_calendar", tr("В день", "On a day"), tr("и в час", "and at an hour"))
            When.DEADLINE -> Triple("ic_hourglass", tr("К сроку", "By a date"), tr("успеть до дня", "done by then"))
            When.SHELF -> Triple("prop_drawer", tr("Отложить", "Put off"), tr("до нужного месяца", "till a month"))
            When.SOMEDAY -> Triple("ic_scroll", tr("Когда-нибудь", "Someday"), tr("идея без срока", "an idea"))
            When.NONE -> Triple("ic_tray", tr("Без даты", "No date"), tr("в любой день", "any day"))
        }
        Choice(icon, s, sub, m == k, mod) {
                m = k
                when (k) {
                    When.DAY -> onChange(t.copy(day = if (t.day > 0) t.day else b.today, shelf = 0, someday = false))
                    When.DEADLINE -> onChange(t.copy(day = 0, time = -1, deadline = if (t.deadline > 0) t.deadline else b.today + 7, shelf = 0, someday = false, kind = 0))
                    When.NONE -> { onChange(t.copy(day = 0, time = -1, deadline = 0, shelf = 0, someday = false, kind = 0)); onDone() }
                    When.SHELF -> onChange(t.copy(day = 0, time = -1, shelf = if (t.shelf > b.today) t.shelf else LocalDate.ofEpochDay(b.today).plusMonths(1).withDayOfMonth(1).toEpochDay(), someday = false, kind = 0))
                    When.SOMEDAY -> { onChange(t.copy(day = 0, time = -1, shelf = 0, someday = true, kind = 0)); onDone() }
                }
            }
        } }) }
    when (m) {
        When.DAY, When.DEADLINE -> {
            val sel = if (m == When.DAY) (if (until) maxOf(t.until, t.day) else t.day) else t.deadline
            fun set(d: Long) = onChange(if (m == When.DEADLINE) t.copy(deadline = d) else if (until) t.copy(until = maxOf(d, t.day)) else t.copy(day = d, until = if (t.trip) maxOf(t.until, d) else t.until))
            var cal by remember { mutableStateOf(false) }
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // a day further off, once picked, stands first
                if (sel > 0 && sel !in b.today..b.today + 6) DayTile(b, sel, true) { cal = true }
                (0..6).forEach { i -> val d = b.today + i; DayTile(b, d, sel == d) { set(d) } }
                MoreTile(tr("другой\nдень", "another\nday")) { cal = true }
            }
            if (cal) DatePick(b, if (sel > 0) sel else b.today) { d -> cal = false; if (d != null) set(d) }
            // the day is after the task is due (#53): said, with the ways out
            if (m == When.DAY && t.deadline > 0 && t.day > t.deadline) Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(C.bad.copy(alpha = .08f)).padding(12.dp)) {
                Text((b.s.names["secretary"] ?: tr("Тесёмка", "Tassel")) + ": " + tr("срок у дела – ${whole(t.deadline)}, а день стоит позже, ${whole(t.day)}. Что поправить?",
                    "it's due on ${whole(t.deadline)}, but the day is later, ${whole(t.day)}. What do we fix?"), style = T.small.copy(color = C.ink))
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (t.deadline >= b.today) Pill(tr("сделать ", "do it ") + fmtDayShort(t.deadline), false, C.ok) { onChange(t.copy(day = t.deadline, until = if (t.trip) maxOf(t.until, t.deadline) else t.until)) }
                    Pill(tr("срок на ", "due on ") + fmtDayShort(t.lastDay), false) { onChange(t.copy(deadline = t.lastDay)) }
                    Pill(tr("без срока", "no due date"), false, C.mute) { onChange(t.copy(deadline = 0)) }
                }
            }
            if (m == When.DAY) {
                Text(tr("ВРЕМЯ", "TIME"), style = T.sec, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val std = listOf(9, 10, 11, 12, 14, 15, 16, 17, 19).map { it * 60 }
                    TimeTile(-1, t.time < 0) { onChange(t.copy(time = -1)) }
                    std.forEach { x -> TimeTile(x, t.time == x) { onChange(t.copy(time = x)) } }
                    if (t.time >= 0 && t.time !in std) TimeTile(t.time, true) { time = true } else MoreTile(tr("другое", "other")) { time = true }
                }
                // two things at one hour (#8): the secretary says so and offers a way out
                val clash = remember(t.day, t.time, t.estimate) { b.clashes(t) }
                if (clash.isNotEmpty()) {
                    val o = clash.first()
                    val span = { x: Task -> if (x.estimate > 0) x.estimate else 60 }
                    val free = remember(t.day, t.time, t.estimate) { b.freeFrom(t) }
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(C.bad.copy(alpha = .08f)).padding(12.dp)) {
                        Text((b.s.names["secretary"] ?: tr("Тесёмка", "Tassel")) + ": " +
                            tr("в это время уже «${o.title}» (${hm(o.time)}–${hm(o.time + span(o))})", "«${o.title}» is already at that hour (${hm(o.time)}–${hm(o.time + span(o))})") +
                            (if (clash.size > 1) tr(" и ещё ${clash.size - 1}", " and ${clash.size - 1} more") else "") +
                            tr(". Два дела в один час не уместить – если только это не горит.", ". Two things in one hour won't fit – unless it's urgent."), style = T.small.copy(color = C.ink))
                        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (free >= 0) Pill(tr("после него, в ${hm(free)}", "after it, at ${hm(free)}"), false, C.ok) { onChange(t.copy(time = free)) }
                            Pill(tr("на завтра", "to tomorrow"), false) { onChange(t.copy(day = t.day + 1)) }
                            Pill(tr("поручить кому-то…", "hand it over…"), false, C.blue, icon = "ic_envelope") { onDelegate() }
                            Pill(tr("горит – оставить", "urgent – keep it"), false, C.bad) { onChange(t.copy(urgent = true)) }
                        }
                    }
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(tr("командировка", "business trip"), t.trip, C.blue, icon = "ic_suitcase") { onChange(t.copy(kind = if (t.trip) 0 else 1, until = if (t.trip) 0 else maxOf(t.until, t.day))); until = false }
                    if (t.trip) Pill(if (until) tr("выбери последний день ↑", "pick the last day ↑") else tr("по ", "till ") + fmtDayShort(maxOf(t.until, t.day)), until) { until = !until }
                }
            }
        }
        When.SHELF -> {
            Text(tr("Архивариус уберёт дело и принесёт его первого числа выбранного месяца.", "The Archivist puts it away and brings it back on the first of that month."),
                style = T.small, modifier = Modifier.padding(top = 10.dp))
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val m0 = YearMonth.from(LocalDate.ofEpochDay(b.today)).plusMonths(1)
                (0 until 12).forEach { i ->
                    val mm = m0.plusMonths(i.toLong()); val d = mm.atDay(1).toEpochDay()
                    Pill(monthShort(mm.monthValue) + if (mm.year != m0.year && mm.monthValue == 1) " ${mm.year}" else "", t.shelf == d) { onChange(t.copy(shelf = d)); onDone() }
                }
            }
        }
        else -> {}
    }
    Btn(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(top = 16.dp)) { onDone() }
    if (time) TimePick(if (t.time >= 0) t.time else 9 * 60) { x -> time = false; if (x != null) onChange(t.copy(time = x)) }
}

/**
 * A task's tags: the ones in use as buttons to tap on and off (the most used first), a line for a new one.
 * The folder's tags are shown as given – the task has them anyway.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsSheet(b: Book, t: Task, onChange: (String) -> Unit) {
    val own = t.tagList
    val fromFolder = b.folderById[t.folderId]?.tagList.orEmpty()
    var fresh by remember { mutableStateOf("") }
    fun set(l: List<String>) = onChange(tagsOf(l.joinToString(",")).joinToString(", "))
    Text(tr("Теги", "Tags"), style = T.title)
    Text(tr("По тегам видно, сколько времени и дел ушло, например, на всех клиентов. В строке записи тег пишется так: +продвижение",
        "Tags show how much time and how many tasks went, say, to all the clients. When jotting down, write a tag like this: +promotion"),
        style = T.small, modifier = Modifier.padding(top = 4.dp))
    if (fromFolder.isNotEmpty()) Text(tr("От папки «${b.folderById[t.folderId]?.title}»: ", "From the folder «${b.folderById[t.folderId]?.title}»: ") + fromFolder.joinToString("  ") { "#$it" },
        style = T.smallB.copy(color = C.mute), modifier = Modifier.padding(top = 8.dp))
    val offer = (b.knownTags + own).distinctBy { it.lowercase() }.filter { o -> fromFolder.none { it.equals(o, true) } }
    if (offer.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        offer.forEach { tag ->
            val on = own.any { it.equals(tag, true) }
            Pill("#$tag", on) { set(if (on) own.filterNot { it.equals(tag, true) } else own + tag) }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(fresh, { fresh = it.replace(",", "") }, tr("Новый тег", "A new tag"), Modifier.weight(1f))
        Spacer(Modifier.size(8.dp))
        Btn(tr("Добавить", "Add"), enabled = tagsOf(fresh).isNotEmpty(), small = true) { set(own + tagsOf(fresh)); fresh = "" }
    }
}

/**
 * The ready lists of steps under a task's checklist: put one in with a tap, save the steps as a new one.
 * «Изменить» lets a list be thrown away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadyLists(b: Book, steps: List<String>, onPut: (app.deskling.data.Checklist) -> Unit) {
    val c = LocalContext.current.container
    var naming by remember { mutableStateOf<String?>(null) }
    var manage by remember { mutableStateOf(false) }
    val lists = b.s.lists
    if (lists.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Вставить готовый список", "Put in a ready list"), style = T.smallB.copy(color = C.mute), modifier = Modifier.weight(1f))
            Text(if (manage) tr("готово", "done") else tr("изменить", "edit"), style = T.smallB.copy(color = C.acc), modifier = Modifier.tap { manage = !manage }.padding(4.dp))
        }
        FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lists.forEach { l ->
                if (manage) Pill("\u00D7 " + l.name, false, C.bad) { c.write { deleteList(l.name); say(tr("Список «${l.name}» убран", "List «${l.name}» removed")) } }
                else Pill(l.name + " \u00B7 " + l.items.size, false, icon = "prop_letter") { onPut(l) }
            }
        }
    }
    if (steps.isNotEmpty()) {
        val name = naming
        if (name == null) Text(tr("Сохранить эти пункты как готовый список…", "Save these steps as a ready list…"), style = T.smallB.copy(color = C.acc),
            modifier = Modifier.padding(top = 12.dp).tap { naming = "" }.padding(vertical = 4.dp))
        else {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(name, { naming = it }, tr("Название: «Публикация поста»", "Name: «Publishing a post»"), Modifier.weight(1f), autoFocus = true)
                Spacer(Modifier.size(8.dp))
                Btn(tr("Сохранить", "Save"), enabled = name.isNotBlank(), small = true) {
                    val n = name.trim(); val l = steps.toList()
                    c.write { saveList(n, l); say(tr("Готовый список «$n» сохранён", "Ready list «$n» saved")) }
                    naming = null
                }
            }
            if (lists.any { it.name.equals(name.trim(), true) }) Text(tr("Список с таким названием заменится.", "The list with this name will be replaced."), style = T.tiny,
                modifier = Modifier.padding(top = 4.dp))
        }
    } else if (lists.isEmpty()) Text(tr("Шаги, которые повторяются, можно сохранить готовым списком и потом вставлять в одно касание.",
        "Steps that come again and again can be saved as a ready list and put in with one tap."), style = T.small, modifier = Modifier.padding(top = 12.dp))
}
