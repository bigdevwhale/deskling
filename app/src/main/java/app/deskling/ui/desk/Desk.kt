package app.deskling.ui.desk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Part
import app.deskling.domain.Tray
import app.deskling.domain.dayShort
import app.deskling.domain.fmtDayShort
import app.deskling.domain.mins
import app.deskling.domain.minsShort
import app.deskling.domain.monthName
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Pic
import app.deskling.ui.art.eggOf
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.Segments
import app.deskling.ui.components.Sheet
import app.deskling.ui.components.card
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.MonthGrid
import app.deskling.ui.tasks.Pill
import app.deskling.ui.tasks.Slip
import app.deskling.ui.tasks.dayTitle
import app.deskling.ui.tasks.folderColor
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth

/** «Стол»: the four tools as things on a shelf above the green cloth – the trays, the board, the timesheet's candle, the desk calendar. */
@Composable
fun DeskScreen(b: Book, nav: Nav) {
    Column(Modifier.fillMaxSize()) {
        Tools(nav.tool) { nav.tool = it }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (nav.tool) {
                0 -> Trays(b, nav)
                1 -> Board(b, nav)
                2 -> Timesheet(b, nav)
                else -> Month(b, nav)
            }
        }
    }
}

/** The shelf of tools: each a pixel thing with its name; the chosen one stands forward on a brass plate. */
@Composable
private fun Tools(sel: Int, onSel: (Int) -> Unit) {
    val tools = listOf(Triple(tr("Лотки", "Trays"), "prop_tray_hot", tr("что важно", "what matters")), Triple(tr("Доска", "Board"), "ic_board", tr("что в работе", "in progress")),
        Triple(tr("Табель", "Timesheet"), "prop_candle", tr("влезает ли", "does it fit")), Triple(tr("Месяц", "Month"), "ic_calendar", tr("по дням", "by day")))
    val wood = C.wood; val wood2 = C.wood2
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp).drawBehind {
        drawRect(wood, Offset(0f, size.height - 10.dp.toPx()), Size(size.width, 7.dp.toPx()))
        drawRect(wood2, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx()))
    }.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tools.forEachIndexed { i, (name, pic, sub) ->
            val on = i == sel
            Column(Modifier.weight(1f).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).background(if (on) C.card else Color.Transparent).tap { onSel(i) }.padding(top = 4.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Pic(pic, if (on) 42.dp else 34.dp, grey = !on, alpha = if (on) 1f else .75f)
                Text(name, style = T.smallB.copy(color = if (on) C.ink else C.mute, fontFamily = app.deskling.ui.theme.Serif))
                Text(sub, style = T.tiny.copy(fontSize = 9.sp), maxLines = 1)
            }
        }
    }
}

/** Something being dragged across the desk: which task, where the finger is (root coordinates), the places it may land. */
private class Drag {
    var task by mutableStateOf<Task?>(null)
    var pos by mutableStateOf(Offset.Zero)
    var origin = Offset.Zero
    val zones = mutableStateMapOf<Any, Rect>()
    fun over(): Any? = if (task == null) null else zones.entries.firstOrNull { it.value.contains(pos) }?.key
}

/** Long-press a slip to pick it up; let go over a zone to drop it there. */
private fun Modifier.dragSource(d: Drag, t: Task, onDrop: (Task, Any?) -> Unit): Modifier = composed {
    var at by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { at = it.positionInRoot() }.pointerInput(t.id) {
        detectDragGesturesAfterLongPress(
            onDragStart = { d.task = t; d.pos = at + it },
            onDrag = { ch, a -> ch.consume(); d.pos += a },
            onDragEnd = { val z = d.over(); val x = d.task; d.task = null; if (x != null) onDrop(x, z) },
            onDragCancel = { d.task = null },
        )
    }
}

private fun Modifier.dropZone(d: Drag, key: Any) = onGloballyPositioned { d.zones[key] = it.boundsInRoot() }

/** The slip under the finger. */
@Composable
private fun Floating(d: Drag) {
    val t = d.task ?: return
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val p = d.pos - d.origin
    Text(t.title, style = T.smallB.copy(color = Color(0xFF2B2418)), maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.offset { IntOffset((p.x - with(dens) { 70.dp.toPx() }).roundToInt(), (p.y - with(dens) { 34.dp.toPx() }).roundToInt()) }
            .size(width = 150.dp, height = 34.dp).rotate(-3f).drawBehind { drawRoundRect(Color(0x55000000), Offset(4f, 6f), size, CornerRadius(6f)) }
            .clip(RoundedCornerShape(4.dp)).background(Color(0xFFFFFBEF)).border(1.5.dp, C.frame, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 7.dp))
}

// ---------------- the trays ----------------

/**
 * Eisenhower's matrix as four wire trays on the green cloth. Each shows its slips; long-press a slip and drag it into another tray,
 * or tap the tray to open it. Unsorted inbox slips wait in a pile at the bottom and can be dragged into a tray too.
 */
@Composable
private fun Trays(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var open by remember { mutableStateOf<Tray?>(null) }
    val d = remember { Drag() }
    val drop: (Task, Any?) -> Unit = { t, z -> if (z is Tray && (Tray.of(t) != z || t.inbox)) c.write { toTray(t, z); say(tr("В лоток «${z.title}»", "Into «${z.title}»")) } }
    Box(Modifier.fillMaxSize().onGloballyPositioned { d.origin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2F5D4A)).drawBehind {
            drawRoundRect(Color(0xFFD9B26A), Offset(6.dp.toPx(), 6.dp.toPx()), Size(size.width - 12.dp.toPx(), size.height - 12.dp.toPx()), CornerRadius(6.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }.padding(12.dp)) {
            Text(tr("← не срочно · срочно →     зажми листок, чтобы переложить", "← not urgent · urgent →     hold a slip to move it"), style = T.mono.copy(color = Color(0xFFD9C9A0), fontSize = 10.sp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), textAlign = TextAlign.Center, maxLines = 1)
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrayBox(b, Tray.MAIN, d, drop, Modifier.weight(1f)) { open = Tray.MAIN }
                TrayBox(b, Tray.HOT, d, drop, Modifier.weight(1f)) { open = Tray.HOT }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrayBox(b, Tray.BIN, d, drop, Modifier.weight(1f)) { open = Tray.BIN }
                TrayBox(b, Tray.PASS, d, drop, Modifier.weight(1f)) { open = Tray.PASS }
            }
            if (b.inbox.isNotEmpty()) {
                Text(tr("Входящие – перетащи в лоток:", "The inbox – drag into a tray:"), style = T.handS.copy(color = Color(0xFFF4ECDB)), modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.inbox.forEach { t -> Paper(t.title, Modifier.dragSource(d, t, drop).tap { nav.push(Screen.TaskEdit(t.id)) }, width = 130.dp) }
                }
            }
        }
        Floating(d)
    }
    open?.let { tr -> TraySheet(b, tr, nav) { open = null } }
}

/** A small paper slip with a title, a little askew. */
@Composable
private fun Paper(title: String, modifier: Modifier = Modifier, width: androidx.compose.ui.unit.Dp? = null, tilt: Float = 0f, hot: Boolean = false) {
    Text(title, style = T.small.copy(color = Color(0xFF2B2418), fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.then(if (width != null) Modifier.size(width = width, height = 28.dp) else Modifier.fillMaxWidth()).rotate(tilt)
            .clip(RoundedCornerShape(3.dp)).background(Color(0xFFFFFBEF)).border(1.dp, if (hot) C.bad else Color(0xFFD8CBB0), RoundedCornerShape(3.dp)).padding(horizontal = 7.dp, vertical = 5.dp))
}

@Composable
private fun TrayBox(b: Book, tray: Tray, d: Drag, drop: (Task, Any?) -> Unit, modifier: Modifier, onClick: () -> Unit) {
    val list = b.tray(tray)
    val tint = when (tray) { Tray.HOT -> Color(0xFFF08A70); Tray.MAIN -> Color(0xFFF2C66A); Tray.PASS -> Color(0xFF9DB8E8); Tray.BIN -> Color(0xFFCFC3A8) }
    val hover = d.over() == tray && d.task?.let { Tray.of(it) != tray || it.inbox } == true
    Column(modifier.fillMaxHeight().dropZone(d, tray).clip(RoundedCornerShape(8.dp)).background(if (hover) Color(0x55FFFFFF) else Color(0x22000000))
        .border(if (hover) 2.dp else 1.dp, if (hover) tint else Color(0x33FFFFFF), RoundedCornerShape(8.dp)).tap(onClick).padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pic(tray.prop, 40.dp)
            Column(Modifier.padding(start = 6.dp).weight(1f)) {
                Text(tray.title, style = T.h3.copy(color = tint, fontFamily = app.deskling.ui.theme.Serif))
                Text(tray.hint.substringAfter("– ").substringAfter("- "), style = T.tiny.copy(color = Color(0xFFD9C9A0), fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${list.size}", style = T.num.copy(color = Color(0xFFF4ECDB), fontSize = 20.sp))
        }
        Spacer(Modifier.height(4.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            list.forEachIndexed { i, t ->
                Paper(t.title, Modifier.dragSource(d, t, drop).tap { onClick() }, tilt = if (i % 2 == 0) -.7f else .7f, hot = b.overdue(t))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TraySheet(b: Book, tray: Tray, nav: Nav, onClose: () -> Unit) {
    val c = LocalContext.current.container
    Sheet(onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pic(tray.prop, 54.dp)
            Column(Modifier.padding(start = 8.dp)) { Text(tray.title, style = T.title); Text(tray.hint, style = T.small) }
        }
        val list = b.tray(tray)
        if (list.isEmpty()) Text(tr("Лоток пуст.", "The tray is empty."), style = T.small, modifier = Modifier.padding(vertical = 20.dp))
        list.forEach { t ->
            Column(Modifier.padding(top = 10.dp)) {
                Slip(b, t, swipe = false) { onClose(); nav.push(Screen.TaskEdit(t.id)) }
                FlowRow(Modifier.padding(top = 5.dp, start = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tray.entries.filter { it != tray }.forEach { o -> Pill("→ " + o.title, false) { c.write { toTray(t, o) } } }
                    when (tray) {
                        Tray.HOT -> if (t.day != b.today) Pill(tr("на сегодня", "today"), false, C.acc) { c.write { moveTo(t, b.today) } }
                        Tray.MAIN -> Pill(tr("назначить день…", "give it a day…"), false) { onClose(); nav.push(Screen.TaskEdit(t.id)) }
                        Tray.PASS -> Pill(tr("отдать Курьеру…", "to the Courier…"), false) { onClose(); nav.push(Screen.TaskEdit(t.id)) }
                        Tray.BIN -> { Pill(tr("когда-нибудь", "someday"), false) { c.write { someday(t) } }; Pill(tr("выбросить", "drop it"), false, C.bad) { c.write { drop(t) } } }
                    }
                }
            }
        }
    }
}

// ---------------- the board ----------------

/**
 * The cork board: three columns of pinned cards – to do, doing, done this week. Long-press a card and drag it to another column,
 * or tap its arrow; the folder tabs above choose whose board it is.
 */
@Composable
private fun Board(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    val f = nav.boardFolder
    val d = remember { Drag() }
    val pool = b.open.filter { !it.inbox && !b.shelved(it) && !it.someday && (f == 0L || it.folderId == f) }
    val cols = listOf(
        tr("Ждёт", "To do") to pool.filter { it.stage == 0 }.sortedBy { if (it.day > 0) it.day else Long.MAX_VALUE },
        tr("В работе", "Doing") to pool.filter { it.stage == 1 },
        tr("Готово", "Done") to b.done.filter { it.doneDay >= b.week && (f == 0L || it.folderId == f) }.sortedByDescending { it.done },
    )
    fun move(t: Task, from: Int, to: Int) = c.write { if (to == from) return@write; if (to >= 2) { complete(t); say(tr("Исполнено: ", "Done: ") + t.title) } else if (from == 2) reopen(t).let { if (to == 0) setStage(it, 0) } else setStage(t, to) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { d.origin = it.positionInRoot() }) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(tr("все папки", "all folders"), f == 0L) { nav.boardFolder = 0 }
                b.folders.filter { it.closed == 0L }.forEach { fo -> Pill(fo.title, f == fo.id, Color(0xFF000000 or fo.color)) { nav.boardFolder = fo.id } }
            }
            val cork = C.cork; val frame = C.wood
            Row(Modifier.weight(1f).fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp).clip(RoundedCornerShape(6.dp)).background(frame).padding(6.dp)
                .clip(RoundedCornerShape(3.dp)).background(cork).drawBehind {
                    val r = app.deskling.domain.Rand(5)
                    repeat(260) { drawCircle(Color(0x22000000), (1f + r.next() * 1.5f) * density, Offset(r.next() * size.width, r.next() * size.height)) }
                }.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cols.forEachIndexed { i, (title, list) ->
                    val hover = d.over() == i
                    Column(Modifier.weight(1f).fillMaxHeight().dropZone(d, i).clip(RoundedCornerShape(4.dp)).background(if (hover) Color(0x33FFFFFF) else Color.Transparent)) {
                        Text("$title · ${list.size}", style = T.smallB.copy(color = Color(0xFF3A2A18)), modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            list.forEach { t ->
                                Card(b, t, i, Modifier.dragSource(d, t) { x, z -> if (z is Int) move(x, i, z) }, onOpen = { nav.push(Screen.TaskEdit(t.id)) }) { to -> move(t, i, to) }
                            }
                        }
                    }
                }
            }
        }
        Floating(d)
    }
}

/** A pinned card: a pushpin, the title, its folder's colour along the bottom, an arrow to move it on (or back). */
@Composable
private fun Card(b: Book, t: Task, col: Int, modifier: Modifier, onOpen: () -> Unit, onMove: (Int) -> Unit) {
    val pins = listOf(Color(0xFFD94F4F), Color(0xFF4F7AD9), Color(0xFFE0B03A), Color(0xFF5EA35E))
    val pin = pins[(t.id % pins.size).toInt()]
    val tab = folderColor(b, t)
    Column(modifier.fillMaxWidth().rotate(((t.id % 5) - 2) * .6f).drawBehind { drawRoundRect(Color(0x33000000), Offset(2f, 3f), size, CornerRadius(3f)) }
        .clip(RoundedCornerShape(3.dp)).background(if (col == 2) Color(0xFFEFE8D8) else Color(0xFFFFFBEF)).tap(onOpen)) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(8.dp).clip(CircleShape).background(pin)) }
        Text(t.title, style = T.small.copy(color = Color(0xFF2B2418), fontSize = 12.sp, lineHeight = 15.sp), maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(listOfNotNull(if (t.day > 0) fmtDayShort(t.day) else null, if (t.estimate > 0) minsShort(t.estimate) else null).joinToString(" · "),
                style = T.mono.copy(fontSize = 9.sp, color = if (b.overdue(t)) C.bad else Color(0xFF7A6A52)), modifier = Modifier.weight(1f), maxLines = 1)
            if (col == 2) Text("↶", style = T.smallB.copy(color = Color(0xFF7A6A52)), modifier = Modifier.tap { onMove(1) }.padding(horizontal = 4.dp))
            else Text(if (col == 1) "✓" else "→", style = T.bodyB.copy(color = if (col == 1) C.stamp else Color(0xFF2F6B4F)), modifier = Modifier.tap { onMove(col + 1) }.padding(horizontal = 4.dp))
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(tab))
    }
}

// ---------------- the timesheet ----------------

/**
 * The reverse calendar. A strip of seven days, each a candle burnt down by what is planned against what is free.
 * Below, the chosen day: its waking hours as a ruler of coloured parts (meals, the commute, rest, meetings), the free hours left,
 * and the planned tasks; if they don't fit, the Clockmaker's «НЕ ВЛЕЗАЕТ» stamp and a button to move the extra to days with room.
 */
@Composable
private fun Timesheet(b: Book, nav: Nav) {
    val c = LocalContext.current.container
    var day by remember { mutableLongStateOf(b.today) }
    val sh = b.sheet(day)
    val clock = b.posts.first { it.kind.id == "clockmaker" }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        // the week strip
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (0..6).forEach { i ->
                val d = b.today + i; val s = b.sheet(d)
                val cap = if (d == b.today && s.left >= 0) s.left else s.free
                val fill = if (cap <= 0) (if (s.planned > 0) 1f else 0f) else (s.planned.toFloat() / cap).coerceIn(0f, 1.3f)
                val on = d == day
                Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) C.card else Color.Transparent).border(if (on) 1.5.dp else 0.dp, if (on) C.frame else Color.Transparent, RoundedCornerShape(8.dp))
                    .tap { day = d }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayShort(LocalDate.ofEpochDay(d).dayOfWeek.value - 1), style = T.tiny.copy(color = if (b.workday(d)) C.ink else C.mute))
                    Candle(fill, s.planned > cap, Modifier.padding(vertical = 3.dp).size(18.dp, 46.dp))
                    Text(if (s.planned == 0) "–" else minsShort(s.planned), style = T.mono.copy(fontSize = 9.sp, color = if (s.planned > cap) C.bad else C.mute), maxLines = 1)
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dayTitle(b, day), style = T.h2, modifier = Modifier.weight(1f))
                if (!b.r.set) Text(tr("настроить", "set up"), style = T.smallB.copy(color = C.acc), modifier = Modifier.tap { nav.push(Screen.Routine) }.padding(6.dp))
                else Box(Modifier.size(36.dp).clip(CircleShape).tap { nav.push(Screen.Routine) }, contentAlignment = Alignment.Center) { Icon(Icons.GEAR, C.mute, 18.dp) }
            }
            DayRuler(b, sh.parts, sh.awake, sh.free, sh.planned)
            val cap = if (day == b.today && sh.left >= 0) sh.left else sh.free
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Свободно", "Free"), style = T.tiny)
                    Text(mins(cap), style = T.num)
                    if (day == b.today && sh.left >= 0 && sh.left != sh.free) Text(tr("из ${minsShort(sh.free)} за день", "of ${minsShort(sh.free)} in the day"), style = T.tiny)
                }
                Column(Modifier.weight(1f)) {
                    Text(tr("В плане", "Planned"), style = T.tiny)
                    Text(mins(sh.planned), style = T.num.copy(color = if (sh.planned > cap) C.bad else C.ink))
                    Text(app.deskling.domain.count(sh.tasks.filter { !it.trip }.size, "дело", "дела", "дел", "task", "tasks"), style = T.tiny)
                }
                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    if (clock.hatched) Creature("clockmaker", if (sh.planned > cap) 3 else 2, 84.dp) else Pic(eggOf("clockmaker"), 40.dp)
                }
            }
            if (sh.planned > cap) {
                val moves = b.unload(day)
                Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(tr("НЕ ВЛЕЗАЕТ", "WON'T FIT"), style = T.h2.copy(color = C.stamp, letterSpacing = 3.sp), modifier = Modifier.rotate(-5f).border(3.dp, C.stamp, RoundedCornerShape(6.dp)).padding(horizontal = 14.dp, vertical = 2.dp))
                }
                Text(tr("Лишние ${minsShort(sh.planned - cap)}. Часовщик предлагает перенести:", "${minsShort(sh.planned - cap)} too much. The Clockmaker suggests moving:"), style = T.small)
                moves.forEach { (t, d) -> Text("· ${t.title} → ${dayTitle(b, d).lowercase()}", style = T.small.copy(color = C.ink), modifier = Modifier.padding(top = 2.dp)) }
                if (moves.isNotEmpty()) Btn(tr("Разгрузить день", "Unload the day"), Modifier.fillMaxWidth().padding(top = 8.dp)) { c.write { unload(moves); say(tr("Перенесено: ${moves.size}", "Moved: ${moves.size}")) } }
                else Text(tr("Переносить нечего: всё срочное или со временем. Может, что-то поручить?", "Nothing to move: it's all urgent or timed. Maybe hand something off?"), style = T.small, modifier = Modifier.padding(top = 4.dp))
            } else if (sh.planned > 0) Text(tr("Влезает, и ещё ${minsShort(cap - sh.planned)} в запасе.", "It fits, with ${minsShort(cap - sh.planned)} to spare."), style = T.handS.copy(color = C.ok), modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(8.dp))
            sh.tasks.forEach { t -> Slip(b, t, Modifier.padding(top = 6.dp), compact = true, showDay = false) { nav.push(Screen.TaskEdit(t.id)) } }
            if (sh.tasks.isEmpty()) Text(tr("На этот день ничего не запланировано.", "Nothing planned for this day."), style = T.small, modifier = Modifier.padding(vertical = 10.dp))
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** A candle for a day: burnt down by the share of free time planned; red flame and a drip when it's over. */
@Composable
private fun Candle(fill: Float, over: Boolean, modifier: Modifier) {
    val wax = Color(0xFFF3E6C4); val drip = C.bad; val wick = Color(0xFF3A2A18)
    Canvas(modifier) {
        val w = size.width * .62f; val x = (size.width - w) / 2
        val top = size.height * .22f; val body = size.height - top
        val left = (1f - fill.coerceAtMost(1f)) * body
        val y = top + (body - left)
        drawRoundRect(wax.copy(alpha = .35f), Offset(x, top), Size(w, body), CornerRadius(3f))
        drawRoundRect(wax, Offset(x, y), Size(w, size.height - y), CornerRadius(3f))
        drawRoundRect(Color(0x55000000), Offset(x, top), Size(w, body), CornerRadius(3f), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
        if (left > 2f || fill == 0f) {
            drawLine(wick, Offset(size.width / 2, y), Offset(size.width / 2, y - 4f), 1.5f)
            drawOval(if (over) drip else Color(0xFFFFB648), Offset(size.width / 2 - 4f, y - 14f), Size(8f, 11f))
        }
        if (over) drawRoundRect(drip, Offset(x + w * .6f, y), Size(w * .25f, body * .3f), CornerRadius(3f))
    }
}

/** The waking day as a ruler: what's taken in muted colours, the free time in paper, the planned part hatched over it. */
@Composable
private fun DayRuler(b: Book, parts: List<Part>, awake: Int, free: Int, planned: Int) {
    val cols = mapOf("meals" to Color(0xFFE0B27A), "road" to Color(0xFF9AA7B8), "rest" to Color(0xFF9CC79A), "chores" to Color(0xFFC9A7D6), "block" to Color(0xFFE39A8E), "event" to Color(0xFF7FA6D9))
    val paper = C.card; val ink = C.ink; val over = C.bad; val acc = C.acc
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
            var x = 0f
            parts.forEach { p ->
                val w = size.width * p.minutes / awake
                drawRect(cols[p.kind] ?: Color.Gray, Offset(x, 0f), Size(w, size.height)); x += w
            }
            val fw = size.width * free / awake
            drawRect(paper, Offset(x, 0f), Size(fw, size.height))
            val pw = (size.width * planned / awake).coerceAtMost(size.width - x + size.width * .02f)
            // hatching for what's planned; red where it runs past the free time
            var hx = x
            while (hx < x + pw) {
                val red = hx > x + fw
                drawLine(if (red) over else acc, Offset(hx, size.height), Offset(hx + 10f, 0f), 3f); hx += 9f
            }
            drawRect(ink, Offset.Zero, size, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
            // hour ticks
            val hrs = awake / 60
            for (h in 0..hrs) { val tx = size.width * h * 60 / awake; drawLine(ink.copy(alpha = .5f), Offset(tx, size.height), Offset(tx, size.height - (if (h % 3 == 0) 10f else 5f)), 1.5f) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            parts.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(cols[p.kind] ?: Color.Gray))
                    Text(" ${p.title} ${minsShort(p.minutes)}", style = T.tiny)
                }
            }
            Text(tr("сон ${minsShort(1440 - awake)}", "sleep ${minsShort(1440 - awake)}"), style = T.tiny)
        }
    }
}

// ---------------- the month ----------------

/** A wall calendar: dots for tasks and deadlines; a tap shows the day. */
@Composable
private fun Month(b: Book, nav: Nav) {
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(b.today))) }
    var day by remember { mutableLongStateOf(b.today) }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().card().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(CircleShape).tap { month = month.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 18.dp) }
                Text(monthName(month.monthValue).replaceFirstChar { it.uppercase() } + " ${month.year}", style = T.h3.copy(fontFamily = app.deskling.ui.theme.Serif), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Box(Modifier.size(38.dp).clip(CircleShape).tap { month = month.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.NEXT, C.ink, 18.dp) }
            }
            MonthGrid(b, month, day, mark = { d -> if (d < b.today) (b.doneByDay[d]?.size ?: 0).coerceAtMost(3) else b.on(d).size + b.deadlinesOn(d).size + b.shelf.count { it.shelf == d } }) { day = it }
        }
        Text(dayTitle(b, day), style = T.h3, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
        val list = (if (day < b.today) b.doneByDay[day].orEmpty() else b.on(day) + b.deadlinesOn(day) + b.shelf.filter { it.shelf == day }).distinctBy { it.id }
        list.forEach { t -> Slip(b, t, Modifier.padding(bottom = 6.dp), compact = true, showDay = false) { nav.push(Screen.TaskEdit(t.id)) } }
        if (list.isEmpty()) Text(tr("Пусто.", "Nothing."), style = T.small)
        if (day >= b.today) Ghost(tr("Дело на этот день", "A task for this day"), Modifier.fillMaxWidth().padding(top = 8.dp), small = true) { nav.push(Screen.TaskEdit(day = day)) }
        Spacer(Modifier.height(20.dp))
    }
}
