package app.deskling.ui.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Contexts
import app.deskling.domain.fmtDayShort
import app.deskling.domain.hm
import app.deskling.domain.minsShort
import app.deskling.domain.monthName
import app.deskling.domain.tr
import app.deskling.ui.art.Pic
import androidx.compose.foundation.shape.CircleShape
import app.deskling.ui.art.Mini
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.tap
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The colour of a folder's tab, or the plain paper edge. */
fun folderColor(b: Book, t: Task): Color = b.folderOf(t)?.let { Color(0xFF000000 or it.color) } ?: C.line

/** The small typed line under a task: when, by when, where, how long, for whom. */
fun meta(b: Book, t: Task, showDay: Boolean = true): String = buildList {
    if (t.trip && t.until > t.day) add("✈ ${fmtDayShort(t.day)}–${fmtDayShort(t.until)}")
    else if (showDay && t.day > 0 && t.day != b.today) add(when (t.day - b.today) { 1L -> tr("завтра", "tomorrow"); -1L -> tr("вчера", "yesterday"); else -> fmtDayShort(t.day) })
    if (t.time >= 0) add(hm(t.time))
    if (t.deadline > 0) add(tr("до ", "by ") + if (t.deadline == b.today) tr("сегодня", "today") else fmtDayShort(t.deadline))
    if (t.shelf > b.today) add(tr("отложено до ", "put off till ") + monthName(LocalDate.ofEpochDay(t.shelf).monthValue, false).let { if (LocalDate.ofEpochDay(t.shelf).dayOfMonth == 1) it else fmtDayShort(t.shelf) })
    if (b.returned(t)) add(tr("вернулось из отложенного", "back from put-off"))
    if (t.waitFor.isNotBlank()) add(tr("ждём: ", "waiting: ") + t.people.joinToString(", "))
    t.contexts.forEach { add("@" + Contexts.title(it)) }
    if (!b.guessed(t)) add("≈" + minsShort(b.est(t)))
    b.folderOf(t)?.let { add(it.title) }
    if (t.repeat.isNotEmpty()) add("↻")
    if (t.items.isNotEmpty()) add("☑ ${t.items.count { it.second }}/${t.items.size}")
}.joinToString(" · ")

/** The pixel thing for a context: the phone for calls, an envelope for the computer, the suitcase for errands, the desk for the office. */
fun contextIcon(ctx: String): String? = when (ctx) { "calls" -> "ic_phone"; "computer" -> "ic_envelope"; "errands" -> "ic_suitcase"; "office" -> "ic_desk"; else -> null }

/** The clerk who minds a task: its folder's, or the Secretary for loose ones. */
fun clerkOf(b: Book, t: Task): String = b.folderOf(t)?.species ?: "secretary"
/** The clerk of [t]'s folder wears the shine ink (#31), or the Secretary does for a loose task. */
fun clerkShiny(b: Book, t: Task): Boolean = b.folderOf(t)?.shiny ?: ("secretary" in b.s.shiny)

/**
 * A task as a slip with its clerk: the creature of its folder (the Secretary for loose ones) sits on the left on a spot of the folder's colour,
 * the title, a line of little things (time, where, how long, by when), and a round mark on the right – tap it to stamp the task done;
 * the clerk cheers. Swipe right also stamps it, left moves it on.
 */
@Composable
fun Slip(b: Book, t: Task, modifier: Modifier = Modifier, compact: Boolean = false, showDay: Boolean = true, swipe: Boolean = true,
         left: String = tr("на завтра", "tomorrow"), onLeft: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalContext.current.container
    val scope = rememberCoroutineScope()
    val stamp = remember(t.id) { Animatable(0f) }
    var gone by remember(t.id) { mutableStateOf(false) }
    val done = !t.open
    val overdue = b.overdue(t)
    val tint = b.folderOf(t)?.let { Color(0xFF000000 or it.color) } ?: C.mute
    val dx = remember(t.id) { Animatable(0f) }
    var w by remember { mutableStateOf(1f) }
    fun stampIt() = scope.launch {
        stamp.animateTo(1f, tween(260)); gone = true
        delay(520)
        c.done(t, tr("Исполнено! +2 скрепки · ", "Done! +2 clips · ") + t.title)
    }
    // taken back with «Отменить»: the stamp comes off
    androidx.compose.runtime.LaunchedEffect(t.open) { if (t.open) { gone = false; stamp.snapTo(0f); dx.snapTo(0f) } }
    val leftAction = onLeft ?: { c.write { moveTo(t, b.today + 1); say(tr("На завтра: ", "Tomorrow: ") + t.title) } }
    val canSwipe = swipe && !done
    Box(modifier.fillMaxWidth().onSizeChanged { w = it.width.toFloat() }, contentAlignment = Alignment.Center) {
    if (canSwipe && dx.value != 0f) Row(Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)).background(if (dx.value > 0) C.okSoft else C.blue.copy(alpha = .15f)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (dx.value > 0) Arrangement.Start else Arrangement.End) {
        Text(if (dx.value > 0) tr("✓ исполнено", "✓ done") else "$left →", style = T.bodyB.copy(color = if (dx.value > 0) C.ok else C.blue))
    }
    Row(Modifier.fillMaxWidth().offset { IntOffset(dx.value.roundToInt(), 0) }.then(if (!canSwipe) Modifier else Modifier.pointerInput(t.id) {
        detectHorizontalDragGestures(onDragEnd = {
            scope.launch {
                when {
                    dx.value > w * .32f -> { dx.animateTo(0f, tween(150)); stampIt() }
                    dx.value < -w * .32f -> { dx.animateTo(-w, tween(150)); leftAction(); dx.snapTo(0f) }
                    else -> dx.animateTo(0f, tween(180))
                }
            }
        }, onDragCancel = { scope.launch { dx.animateTo(0f) } }) { _, d -> scope.launch { dx.snapTo((dx.value + d).coerceIn(-w * .6f, w * .6f)) } }
    }).alpha(if (gone) .45f else 1f).drawBehind {
        drawRoundRect(C.shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(16.dp.toPx()))
    }.clip(RoundedCornerShape(16.dp)).background(if (done) C.card2 else C.card).tap(onClick)
        .padding(start = 6.dp, end = 8.dp, top = if (compact) 5.dp else 7.dp, bottom = if (compact) 5.dp else 7.dp), verticalAlignment = Alignment.CenterVertically) {
        // the clerk on a spot of the folder's colour
        val sz = if (compact) 38.dp else 46.dp
        Box(Modifier.size(sz).clip(CircleShape).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) {
            Mini(clerkOf(b, t), sz * .92f, shiny = clerkShiny(b, t), frame = if (stamp.value > .3f || done) 4 else if (overdue) 1 else 2)
            if (t.frog == b.today && t.open) Pic("ic_frog", sz * .42f, Modifier.align(Alignment.BottomEnd))
            if (t.trip) Pic("ic_suitcase", sz * .42f, Modifier.align(Alignment.BottomEnd))
        }
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.open && (t.urgent || t.important)) { Box(Modifier.size(7.dp).clip(CircleShape).background(if (t.urgent) C.bad else C.gold)); Spacer(Modifier.width(5.dp)) }
                Text(t.title, style = T.bodyB.copy(fontSize = if (compact) 14.sp else 15.sp, textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) C.mute else C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val open = t.open && t.items.isNotEmpty() && t.id in Unfolded.ids
            Things(b, t, showDay, overdue, onItems = if (t.open && t.items.isNotEmpty()) ({ if (t.id in Unfolded.ids) Unfolded.ids -= t.id else Unfolded.ids += t.id }) else null, unfolded = open)
            // the checklist unfolded right in the list (#39): tick a step without opening the task
            if (open) Column(Modifier.padding(top = 4.dp)) {
                t.steps.forEach { s ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).tap { c.write { toggleStep(t, s.text) } }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).clip(CircleShape).then(if (s.done) Modifier.background(C.stamp) else Modifier.border(1.5.dp, C.ink.copy(alpha = .3f), CircleShape)), contentAlignment = Alignment.Center) {
                            if (s.done) Icon(Icons.CHECK, Color.White, 12.dp)
                        }
                        Text(s.text, style = T.small.copy(color = if (s.done) C.mute else C.ink, textDecoration = if (s.done) TextDecoration.LineThrough else null),
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        val when_ = listOfNotNull(s.day.takeIf { it > 0 }?.let { stepDay(b, it) }, s.by.takeIf { it > 0 }?.let { tr("до ", "by ") + stepDay(b, it) }).joinToString(" · ")
                        if (when_.isNotEmpty()) Text(when_, style = T.tiny.copy(color = if (!s.done && (s.by in 1..b.today + 1 || s.day in 1 until b.today)) C.bad else C.mute), maxLines = 1,
                            modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
        // the round mark to stamp
        Box(Modifier.size(34.dp).clip(CircleShape).tap { if (done) c.write { reopen(t) } else stampIt() }, contentAlignment = Alignment.Center) {
            val ring = C.ink.copy(alpha = .3f); val red = C.stamp
            Canvas(Modifier.size(24.dp)) {
                if (done || stamp.value > .4f) {
                    drawCircle(red)
                    drawLine(Color.White, Offset(size.width * .28f, size.height * .52f), Offset(size.width * .45f, size.height * .7f), 2.4.dp.toPx())
                    drawLine(Color.White, Offset(size.width * .45f, size.height * .7f), Offset(size.width * .75f, size.height * .32f), 2.4.dp.toPx())
                } else drawCircle(ring, style = Stroke(1.8.dp.toPx()))
            }
        }
    }
    if (stamp.value > 0f) Text(tr("ИСПОЛНЕНО", "DONE"), style = T.h3.copy(color = C.stamp, letterSpacing = 3.sp),
        modifier = Modifier.rotate(-6f).scale(1.6f - .6f * stamp.value).alpha(stamp.value).border(2.dp, C.stamp, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 1.dp))
    }
}

/** The little things under a title: the time, an icon for where, how long, by when, for whom, how far the checklist got. */
@Composable
fun Things(b: Book, t: Task, showDay: Boolean, overdue: Boolean, onItems: (() -> Unit)? = null, unfolded: Boolean = false) {
    val mute = C.mute
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (overdue) Text(tr("просрочено", "overdue"), style = T.tiny.copy(color = Color.White), modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(C.bad).padding(horizontal = 5.dp, vertical = 1.dp))
        if (t.trip && t.until > t.day) Text("${fmtDayShort(t.day)}–${fmtDayShort(t.until)}", style = T.smallB.copy(color = mute))
        else if (showDay && t.day > 0 && t.day != b.today && !overdue) Text(when (t.day - b.today) { 1L -> tr("завтра", "tomorrow"); else -> fmtDayShort(t.day) }, style = T.smallB.copy(color = mute))
        if (t.time >= 0) Text(hm(t.time), style = T.smallB.copy(color = C.ink))
        t.contexts.forEach { k -> contextIcon(k)?.let { Pic(it, 16.dp) } ?: Text("@" + Contexts.title(k), style = T.small) }
        if (!b.guessed(t)) Text("≈" + minsShort(b.est(t)), style = T.small)
        t.tagList.take(2).forEach { Text("#$it", style = T.smallB.copy(color = C.acc), maxLines = 1) }
        if (t.deadline > 0 && !overdue) Text(tr("до ", "by ") + if (t.deadline == b.today) tr("сегодня", "today") else fmtDayShort(t.deadline), style = T.small.copy(color = if (t.open && t.deadline - b.today <= 1) C.bad else mute)) // a done task's date no longer burns (#43)
        if (t.waitFor.isNotBlank()) Text(tr("ждём: ", "waiting: ") + t.waitFor, style = T.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (t.shelf > b.today) Text(tr("до ", "till ") + monthName(LocalDate.ofEpochDay(t.shelf).monthValue, false), style = T.small)
        if (t.items.isNotEmpty()) Text("☑ ${t.items.count { it.second }}/${t.items.size}" + if (onItems != null) (if (unfolded) " ▴" else " ▾") else "",
            style = if (onItems != null) T.smallB.copy(color = C.acc) else T.small,
            modifier = if (onItems != null) Modifier.clip(RoundedCornerShape(6.dp)).background(C.accSoft).tap(onItems).padding(horizontal = 5.dp, vertical = 1.dp) else Modifier)
        if (t.repeat.isNotEmpty()) Text("↻", style = T.small)
        // time logged on it; a green dot while the stopwatch runs on it
        if (b.runningFor(t)) Box(Modifier.size(8.dp).clip(CircleShape).background(C.ok))
        val worked = b.spentOn(t)
        if (worked > 0) Text("⏱ " + minsShort(worked), style = T.small.copy(color = if (b.runningFor(t)) C.ok else mute), maxLines = 1, softWrap = false)
    }
}


/** Tasks whose checklist is unfolded in the lists (#39), for as long as the app runs. */
object Unfolded { var ids by androidx.compose.runtime.mutableStateOf(setOf<Long>()) }

/** The day as a row of dots, one per task of today: stamped red when done. */
@Composable
fun DayDots(b: Book, modifier: Modifier = Modifier) {
    val done = b.doneToday.size; val total = done + b.todayList.size
    if (total == 0) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(minOf(total, 12)) { i ->
            Box(Modifier.size(10.dp).clip(CircleShape).then(if (i < done) Modifier.background(C.stamp) else Modifier.border(1.5.dp, C.ink.copy(alpha = .25f), CircleShape)))
        }
        if (total > 12) Text("+${total - 12}", style = T.tiny)
        Text("  $done/$total", style = T.smallB.copy(color = C.mute))
    }
}

/**
 * The task to do now, large: its clerk at work on a spot of the folder's colour, the title, the little things, and the stamp button.
 */
@Composable
fun NowCard(b: Book, t: Task, onOpen: () -> Unit) {
    val c = LocalContext.current.container
    val tint = b.folderOf(t)?.let { Color(0xFF000000 or it.color) } ?: C.acc
    Row(Modifier.fillMaxWidth().drawBehind { drawRoundRect(C.shadow, Offset(0f, 2.dp.toPx()), size, CornerRadius(14.dp.toPx())) }
        .clip(RoundedCornerShape(14.dp)).background(C.card).tap(onOpen), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 96.dp, height = 104.dp).background(tint.copy(alpha = .16f)), contentAlignment = Alignment.BottomCenter) {
            app.deskling.ui.art.Creature(clerkOf(b, t), 3, 92.dp, shiny = clerkShiny(b, t))
            if (t.frog == b.today) Pic("ic_frog", 30.dp, Modifier.align(Alignment.TopStart).padding(4.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(if (t.frog == b.today) tr("Трудное – начни с него", "The hardest – start with it") else if (b.overdue(t)) tr("Хвост со вчера", "Left from before") else tr("Сейчас", "Now"),
                style = T.handS.copy(color = if (b.overdue(t)) C.bad else C.mute))
            Text(t.title, style = T.h3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Things(b, t, showDay = false, overdue = false)
            Text(tr("Исполнено", "Done"), style = T.smallB.copy(color = Color.White), modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(C.stamp)
                .tap { c.write { done(t, tr("Исполнено: ", "Done: ") + t.title) } }.padding(horizontal = 14.dp, vertical = 6.dp))
        }
    }
}
