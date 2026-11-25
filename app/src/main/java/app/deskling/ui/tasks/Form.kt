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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import app.deskling.domain.Book
import app.deskling.domain.Contexts
import app.deskling.domain.Lang
import app.deskling.domain.Parse
import app.deskling.domain.Tray
import app.deskling.domain.dayShort
import app.deskling.domain.fmtDayShort
import app.deskling.domain.hm
import app.deskling.domain.minsShort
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
        // four quiet buttons instead of typing
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val whenSet = d.day > 0 || d.time >= 0
            QuickBtn("calendar", if (whenSet) listOfNotNull(if (d.day > 0) shortDay(b, d.day) else null, if (d.time >= 0) hm(d.time) else null).joinToString(", ") else tr("Когда", "When"), whenSet, Modifier) { pick = "when" }
            val fTitle = oFolder?.let { b.folderById[it]?.title } ?: d.folder.takeIf { it.isNotBlank() }
            QuickBtn("folder", fTitle ?: tr("Папка", "Folder"), fTitle != null, Modifier) { pick = "folder" }
            QuickBtn("hourglass", if (d.estimate > 0) minsShort(d.estimate) else tr("Время", "Time"), d.estimate > 0, Modifier) { pick = "est" }
            QuickBtn(null, "!", d.important, Modifier, C.gold) { oImp = !oImp }
        }
        // what was understood, said plainly
        if (text.isNotBlank()) Plainly(b, d)
        else Examples { text = it }
        Spacer(Modifier.height(16.dp))
        Btn(tr("Записать", "Write it down"), Modifier.fillMaxWidth(), enabled = d.title.isNotBlank()) { save(false) }
        if (d.title.isNotBlank()) Text(tr("Записать и добавить ещё одно", "Write it and add another"), style = T.smallB.copy(color = C.acc), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).tap { save(true) })
    }
    when (pick) {
        "when" -> Popup({ pick = null }) {
            Text(tr("Когда", "When"), style = T.h2)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("сегодня", "today"), d.day == b.today) { oDay = b.today }
                Pill(tr("завтра", "tomorrow"), d.day == b.today + 1) { oDay = b.today + 1 }
                (2..6).forEach { i -> val x = b.today + i; Pill(dayShort(LocalDate.ofEpochDay(x).dayOfWeek.value - 1) + " " + LocalDate.ofEpochDay(x).dayOfMonth, d.day == x) { oDay = x } }
                Pill(tr("другой день…", "another day…"), false) { pick = "day" }
            }
            Text(tr("ВРЕМЯ", "TIME"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("любое", "any"), d.time < 0) { oTime = null }
                listOf(9, 10, 12, 14, 15, 17, 19).forEach { h -> Pill(hm(h * 60), d.time == h * 60) { oTime = h * 60 } }
                Pill(tr("другое…", "other…"), false) { pick = "time" }
            }
            Btn(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(top = 16.dp)) { pick = null }
        }
        "day" -> DatePick(b, if (d.day > 0) d.day else b.today) { x -> pick = "when"; if (x != null) oDay = x }
        "time" -> TimePick(if (d.time >= 0) d.time else 10 * 60) { x -> pick = "when"; if (x != null) oTime = x }
        "est" -> Popup({ pick = null }) {
            Text(tr("Сколько займёт?", "How long will it take?"), style = T.h2)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ESTIMATES.forEach { m -> Pill(minsShort(m), d.estimate == m) { oEst = m; pick = null } }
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
        if (d.context.isNotEmpty()) add("@" + Contexts.title(d.context))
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
            Mini(f.species, 28.dp)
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
            repeat = seed?.repeat ?: "", inbox = false, folderIdFrom(b, seed?.folder))
    }
    var t by remember(scr.id) { mutableStateOf(base) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var del by remember { mutableStateOf(false) }
    val items = remember { mutableStateListOf<Pair<String, Boolean>>().apply { addAll(base.items) } }
    val mode = when { t.someday -> When.SOMEDAY; t.shelf > 0 -> When.SHELF; t.day > 0 -> When.DAY; t.deadline > 0 -> When.DEADLINE; else -> When.NONE }

    fun result(): Task {
        var r = t.withItems(items.toList()).copy(title = t.title.trim())
        if (r.remind > 0 && r.time >= 0 && r.day > 0 && old?.let { it.day != r.day || it.time != r.time } != false) r = r.copy(remind = c.at(r.day, r.time) - remindBefore(old, r))
        if (r.day == 0L) r = r.copy(remind = 0, repeat = if (r.deadline > 0) r.repeat else "")
        return r.copy(inbox = old != null && r.inbox && mode == When.NONE && r.folderId == 0L)
    }
    fun back() { if (t.title.isNotBlank() && (old == null || result() != old)) { val r = result(); c.write { saveTask(r) } }; nav.pop() }

    androidx.activity.compose.BackHandler { back() }
    Column(Modifier.fillMaxSize().background(C.bg).tap {}.statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            // the header: the folder's colour, the clerk at work, the task's marks
            val folder = b.folderById[t.folderId]
            val tint = folder?.let { Color(0xFF000000 or it.color) } ?: C.acc
            Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(tint.copy(alpha = .28f), tint.copy(alpha = .08f))))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).tap { back() }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 22.dp) }
                    Spacer(Modifier.weight(1f))
                    if (old != null) Box(Modifier.size(44.dp).clip(CircleShape).tap { del = true }, contentAlignment = Alignment.Center) { Icon(Icons.TRASH, C.mute, 20.dp) }
                }
                Creature(clerkOf(b, t), if (!t.open) 4 else if (b.overdue(t)) 1 else 3, 128.dp, Modifier.align(Alignment.BottomEnd).padding(end = 12.dp))
                Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 12.dp, end = 150.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(folder?.let { "${it.name} · ${it.title}" } ?: tr("Секретарь · без папки", "Secretary · no folder"), style = T.smallB.copy(color = C.ink.copy(alpha = .7f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (old == null) Badge(tr("новое дело", "new task"), C.acc)
                        if (!t.open) Badge(tr("исполнено", "done"), C.stamp)
                        if (t.frog == b.today && t.open) Badge(tr("🐸 трудное дело дня", "🐸 hardest task"), C.ok)
                        if (b.overdue(t)) Badge(tr("просрочено", "overdue"), C.bad)
                        if (t.open && !t.trip && (t.urgent || t.important)) Badge(Tray.of(t).title.lowercase(), if (t.urgent) C.bad else C.gold)
                        if (t.trip) Badge(tr("командировка", "business trip"), C.blue)
                        if (t.waitFor.isNotBlank()) Badge(tr("жду ответа", "waiting"), C.blue)
                    }
                }
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Field(t.title, { t = t.copy(title = it) }, tr("Что сделать", "What to do"), Modifier.fillMaxWidth().padding(top = 10.dp), style = T.h2, single = false, autoFocus = old == null && t.title.isEmpty())
                Field(t.note, { t = t.copy(note = it) }, tr("Заметка, телефон, ссылка…", "A note, a phone number, a link…"), Modifier.fillMaxWidth().padding(top = 6.dp), single = false)
                // the four main things as tiles
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile(tr("Когда", "When"), Modifier.weight(1f), { sheet = "when" }) { CalPage(b, t) }
                    Tile(tr("Папка", "Folder"), Modifier.weight(1f), { sheet = "folder" }) {
                        Mini(clerkOf(b, t), 52.dp)
                        Text(folder?.title ?: tr("без папки", "none"), style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!t.trip) Tile(tr("Лоток", "Tray"), Modifier.weight(1f), { sheet = "tray" }) {
                        Pic(Tray.of(t).prop, 48.dp)
                        Text(Tray.of(t).title, style = T.smallB.copy(color = when (Tray.of(t)) { Tray.HOT -> C.bad; Tray.MAIN -> C.gold; Tray.PASS -> C.blue; else -> C.ink }))
                    }
                    Tile(tr("Займёт", "Takes"), Modifier.weight(1f), { sheet = "est" }) {
                        Pic("prop_hourglass", 48.dp, grey = t.estimate == 0)
                        Text(if (t.estimate > 0) "≈ " + minsShort(t.estimate) else tr("не знаю", "not sure"), style = T.smallB)
                    }
                }
                // the rest as short lines
                Column(Modifier.fillMaxWidth().padding(top = 10.dp).card()) {
                    Line("phone", tr("Где / как", "Where / how"), if (t.context.isNotEmpty()) "@" + Contexts.title(t.context) else tr("неважно", "anywhere")) { sheet = "ctx" }
                    Line("envelope", tr("Жду ответа", "Waiting for"), t.waitFor.ifBlank { "—" }) { sheet = "wait" }
                    if (t.day > 0) {
                        Line("bell", tr("Напомнить", "Remind"), remindText(b, t, c)) { sheet = "remind" }
                        Line("scroll", tr("Повтор", "Repeat"), repeatName(t.repeat)) { sheet = "repeat" }
                    }
                    Line("clip", if (t.trip) tr("В дорогу", "To pack") else tr("Пункты", "Checklist"),
                        if (items.isEmpty()) tr("добавить", "add") else "${items.count { it.second }} / ${items.size}", last = true) { sheet = "items" }
                }
                // the checklist right here, to tick without opening anything
                if (items.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    items.forEachIndexed { i, (txt, on) ->
                        Row(Modifier.fillMaxWidth().tap { items[i] = txt to !on }.padding(vertical = 5.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(22.dp).clip(CircleShape).then(if (on) Modifier.background(C.stamp) else Modifier.border(1.5.dp, C.ink.copy(alpha = .3f), CircleShape)), contentAlignment = Alignment.Center) {
                                if (on) Icon(Icons.CHECK, Color.White, 14.dp)
                            }
                            Text(txt, style = T.body.copy(color = if (on) C.mute else C.ink), modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        // the stamps at the bottom
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (old == null) Btn(tr("Записать", "Save"), Modifier.fillMaxWidth(), enabled = t.title.isNotBlank()) { val r = result(); c.write { saveTask(r) }; nav.pop() }
            else if (t.open) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(tr("Исполнено", "Done"), Modifier, color = C.stamp) { val r = result(); c.write { saveTask(r); complete(r); say(tr("Исполнено: ", "Done: ") + r.title) }; nav.pop() }
                Ghost(if (old.frog == b.today) tr("Не трудное", "Not the hardest") else tr("🐸 Трудное", "🐸 Hardest"), Modifier.weight(1f)) {
                    val r = result(); c.write { saveTask(r); setFrog(if (old.frog == b.today) null else r.copy(id = old.id)) }; nav.pop()
                }
            } else Ghost(tr("Вернуть в работу", "Reopen"), Modifier.fillMaxWidth()) { c.write { reopen(t) }; nav.pop() }
        }
    }

    when (sheet) {
        "when" -> Sheet({ sheet = null }) { WhenSheet(b, t, mode, onChange = { t = it }) { sheet = null } }
        "folder" -> Sheet({ sheet = null }) {
            Text(tr("Папка", "Folder"), style = T.title); Spacer(Modifier.height(8.dp))
            FolderList(b, t.folderId) { t = t.copy(folderId = it); sheet = null }
            Ghost(tr("+ Новая папка", "+ New folder"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) { sheet = null; nav.push(Screen.FolderEdit()) }
        }
        "tray" -> Sheet({ sheet = null }) {
            Text(tr("Лоток", "Tray"), style = T.title)
            Text(tr("Насколько срочно и насколько важно.", "How urgent and how important."), style = T.small)
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Tray.HOT to (true to true), Tray.MAIN to (false to true), Tray.PASS to (true to false), Tray.BIN to (false to false)).forEach { (tr0, f) ->
                    val on = Tray.of(t) == tr0
                    Row(Modifier.fillMaxWidth().card(color = if (on) C.accSoft else null).tap { t = t.copy(urgent = f.first, important = f.second); sheet = null }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Pic(tr0.prop, 44.dp)
                        Column(Modifier.padding(start = 10.dp)) { Text(tr0.title, style = T.bodyB); Text(tr0.hint, style = T.small) }
                    }
                }
            }
        }
        "est" -> Sheet({ sheet = null }) {
            Text(tr("Сколько займёт?", "How long will it take?"), style = T.title)
            Text(tr("Это нужно Табелю: так видно, влезает ли день.", "The timesheet needs it to see whether the day fits."), style = T.small)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("не знаю", "not sure"), t.estimate == 0) { t = t.copy(estimate = 0); sheet = null }
                ESTIMATES.forEach { m -> Pill(minsShort(m), t.estimate == m) { t = t.copy(estimate = m); sheet = null } }
            }
        }
        "ctx" -> Sheet({ sheet = null }) {
            Text(tr("Где или как", "Where or how"), style = T.title)
            Text(tr("По этим меткам в «Делах» можно отобрать, например, все звонки.", "In «Tasks» these let you pick out, say, all the calls."), style = T.small)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("неважно", "anywhere"), t.context.isEmpty()) { t = t.copy(context = ""); sheet = null }
                (Contexts.std + b.s.contexts).distinct().forEach { k -> Pill("@" + Contexts.title(k), t.context == k) { t = t.copy(context = k); sheet = null } }
            }
        }
        "wait" -> Sheet({ sheet = null }) {
            var w by remember { mutableStateOf(t.waitFor) }
            Text(tr("Поручено или жду ответа", "Handed off or waiting"), style = T.title)
            Text(tr("Кому поручил{|а} это дело или чей ответ ждёшь. Напомню на пятничной планёрке.", "Who you handed it to, or whose answer you wait for. I will bring it up on Friday.").let { app.deskling.domain.Say.g(it) }, style = T.small)
            Field(w, { w = it }, tr("От кого: Петров, бухгалтерия…", "Who: Peters, accounts…"), Modifier.fillMaxWidth().padding(top = 10.dp), autoFocus = true)
            val known = b.tasks.map { it.waitFor.trim() }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }.take(8)
            if (known.isNotEmpty()) FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                known.forEach { k -> Pill(k, w == k) { w = k } }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(tr("Готово", "Done"), Modifier.weight(1f)) { t = t.copy(waitFor = w.trim()); sheet = null }
                if (t.waitFor.isNotEmpty()) Ghost(tr("Не жду", "Not waiting"), Modifier.weight(1f), small = true) { t = t.copy(waitFor = ""); sheet = null }
            }
        }
        "remind" -> Sheet({ sheet = null }) {
            Text(tr("Напомнить", "Remind"), style = T.title)
            val at = if (t.time >= 0) c.at(t.day, t.time) else c.at(t.day, b.r.open)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("не напоминать", "no"), t.remind == 0L) { t = t.copy(remind = 0); sheet = null }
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
            Text(tr("Повторять", "Repeat"), style = T.title)
            Text(tr("Когда дело сделано, следующее появится само.", "When it's done, the next one appears by itself."), style = T.small)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("", "d", "wd", "w", "m", "y").forEach { r -> Pill(repeatName(r), t.repeat == r) { t = t.copy(repeat = r); sheet = null } }
            }
        }
        "items" -> Sheet({ sheet = null }) {
            var newItem by remember { mutableStateOf("") }
            Text(if (t.trip) tr("Собрать в дорогу", "To pack") else tr("Пункты", "Checklist"), style = T.title)
            items.forEachIndexed { i, (s, on) ->
                Row(Modifier.fillMaxWidth().tap { items[i] = s to !on }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(4.dp)).border(1.5.dp, C.frame, RoundedCornerShape(4.dp)).background(if (on) C.accSoft else Color.Transparent), contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.CHECK, C.acc, 16.dp)
                    }
                    Text(s, style = T.body.copy(color = if (on) C.mute else C.ink), modifier = Modifier.weight(1f).padding(start = 10.dp))
                    Box(Modifier.size(30.dp).tap { items.removeAt(i) }, contentAlignment = Alignment.Center) { Icon(Icons.CLOSE, C.mute, 14.dp) }
                }
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Field(newItem, { newItem = it }, if (t.trip) tr("Паспорт, зарядка, костюм…", "Passport, charger, suit…") else tr("Новый пункт", "A new item"), Modifier.weight(1f), autoFocus = items.isEmpty())
                Box(Modifier.padding(start = 6.dp).size(42.dp).clip(CircleShape).background(C.accSoft).tap { if (newItem.isNotBlank()) { items.add(newItem.trim() to false); newItem = "" } },
                    contentAlignment = Alignment.Center) { Icon(Icons.PLUS, C.acc, 20.dp) }
            }
            if (t.trip && items.isEmpty()) Text(tr("Взять стандартный список", "Use the standard list"), style = T.smallB.copy(color = C.acc), modifier = Modifier.padding(top = 8.dp).tap {
                items.addAll((if (Lang.ru) listOf("Паспорт", "Билеты", "Зарядка", "Ноутбук", "Документы для встречи", "Смена одежды") else
                    listOf("Passport", "Tickets", "Charger", "Laptop", "Papers for the meeting", "A change of clothes")).map { it to false })
            })
            Btn(tr("Готово", "Done"), Modifier.fillMaxWidth().padding(top = 14.dp)) { if (newItem.isNotBlank()) items.add(newItem.trim() to false); sheet = null }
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

private fun folderIdFrom(b: Book, tag: String?): Long = if (tag.isNullOrBlank()) 0 else b.folders.firstOrNull { it.closed == 0L && it.title.startsWith(tag, true) }?.id ?: 0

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
private fun WhenSheet(b: Book, t: Task, mode: When, onChange: (Task) -> Unit, onDone: () -> Unit) {
    var m by remember { mutableStateOf(mode) }
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(listOf(t.day, t.deadline, b.today).first { it > 0 }))) }
    var time by remember { mutableStateOf(false) }
    var until by remember { mutableStateOf(false) }
    Text(tr("Когда", "When"), style = T.title)
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(When.DAY to tr("в день", "on a day"), When.DEADLINE to tr("к сроку", "by a date"), When.NONE to tr("без даты", "no date"),
            When.SHELF to tr("отложить до месяца", "put off till a month"), When.SOMEDAY to tr("когда-нибудь", "someday")).forEach { (k, s) ->
            Pill(s, m == k) {
                m = k
                when (k) {
                    When.DAY -> onChange(t.copy(day = if (t.day > 0) t.day else b.today, shelf = 0, someday = false))
                    When.DEADLINE -> onChange(t.copy(day = 0, time = -1, deadline = if (t.deadline > 0) t.deadline else b.today + 7, shelf = 0, someday = false, kind = 0))
                    When.NONE -> { onChange(t.copy(day = 0, time = -1, deadline = 0, shelf = 0, someday = false, kind = 0)); onDone() }
                    When.SHELF -> onChange(t.copy(day = 0, time = -1, shelf = if (t.shelf > b.today) t.shelf else LocalDate.ofEpochDay(b.today).plusMonths(1).withDayOfMonth(1).toEpochDay(), someday = false, kind = 0))
                    When.SOMEDAY -> { onChange(t.copy(day = 0, time = -1, shelf = 0, someday = true, kind = 0)); onDone() }
                }
            }
        }
    }
    when (m) {
        When.DAY, When.DEADLINE -> {
            val sel = if (m == When.DAY) (if (until) maxOf(t.until, t.day) else t.day) else t.deadline
            fun set(d: Long) = onChange(if (m == When.DEADLINE) t.copy(deadline = d) else if (until) t.copy(until = maxOf(d, t.day)) else t.copy(day = d, until = if (t.trip) maxOf(t.until, d) else t.until))
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..6).forEach { i ->
                    val d = b.today + i
                    Pill(when (i) { 0 -> tr("сегодня", "today"); 1 -> tr("завтра", "tomorrow"); else -> dayShort(LocalDate.ofEpochDay(d).dayOfWeek.value - 1) + " " + LocalDate.ofEpochDay(d).dayOfMonth }, sel == d) { set(d) }
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 10.dp).card().padding(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).tap { month = month.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 18.dp) }
                    Text(monthName(month.monthValue).replaceFirstChar { it.uppercase() } + " ${month.year}", style = T.bodyB, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    Box(Modifier.size(36.dp).clip(CircleShape).tap { month = month.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.NEXT, C.ink, 18.dp) }
                }
                MonthGrid(b, month, sel) { set(it) }
            }
            if (m == When.DAY) {
                Text(tr("ВРЕМЯ", "TIME"), style = T.sec, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val std = listOf(9, 10, 11, 12, 14, 15, 16, 17, 19).map { it * 60 }
                    Pill(tr("любое", "any"), t.time < 0) { onChange(t.copy(time = -1)) }
                    std.forEach { x -> Pill(hm(x), t.time == x) { onChange(t.copy(time = x)) } }
                    Pill(if (t.time >= 0 && t.time !in std) hm(t.time) else tr("другое…", "other…"), t.time >= 0 && t.time !in std) { time = true }
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(tr("✈ командировка", "✈ business trip"), t.trip) { onChange(t.copy(kind = if (t.trip) 0 else 1, until = if (t.trip) 0 else maxOf(t.until, t.day))); until = false }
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
