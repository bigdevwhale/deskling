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
    if (t.shelf > b.today) add(tr("под сукном до ", "shelved till ") + monthName(LocalDate.ofEpochDay(t.shelf).monthValue, false).let { if (LocalDate.ofEpochDay(t.shelf).dayOfMonth == 1) it else fmtDayShort(t.shelf) })
    if (b.returned(t)) add(tr("вернулось из-под сукна", "back from the shelf"))
    if (t.waitFor.isNotBlank()) add(tr("ждём: ", "waiting: ") + t.waitFor)
    if (t.context.isNotEmpty()) add("@" + Contexts.title(t.context))
    if (t.estimate > 0) add("≈" + minsShort(t.estimate))
    b.folderOf(t)?.let { add(it.title) }
    if (t.repeat.isNotEmpty()) add("↻")
    if (t.items.isNotEmpty()) add("☑ ${t.items.count { it.second }}/${t.items.size}")
}.joinToString(" · ")

/**
 * A task as a paper slip: the folder's coloured tab on the left, the title, the typed line, and a little box to stamp it done.
 * Stamping plays the red «ИСПОЛНЕНО» and then files the slip away.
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
    val tab = folderColor(b, t)
    val paper = if (done) C.card2 else C.card
    // a swipe: to the right stamps it done, to the left moves it on (tomorrow, by default)
    val dx = remember(t.id) { Animatable(0f) }
    var w by remember { mutableStateOf(1f) }
    fun stampIt() = scope.launch {
        stamp.animateTo(1f, tween(260)); gone = true
        delay(420)
        c.complete(t)
        c.say(tr("Исполнено: ", "Done: ") + t.title)
    }
    val leftAction = onLeft ?: { c.write { moveTo(t, b.today + 1); say(tr("На завтра: ", "Tomorrow: ") + t.title) } }
    val canSwipe = swipe && !done
    Box(modifier.fillMaxWidth().onSizeChanged { w = it.width.toFloat() }, contentAlignment = Alignment.Center) {
    if (canSwipe && dx.value != 0f) Row(Modifier.matchParentSize().clip(RoundedCornerShape(6.dp)).background(if (dx.value > 0) C.okSoft else C.blue.copy(alpha = .15f)).padding(horizontal = 16.dp),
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
    }).alpha(if (gone) .35f else 1f).drawBehind {
        drawRoundRect(C.frame.copy(alpha = .6f), Offset(0f, 2.dp.toPx()), size, CornerRadius(6.dp.toPx()))
    }.clip(RoundedCornerShape(6.dp)).background(paper).border(1.dp, C.frame.copy(alpha = .7f), RoundedCornerShape(6.dp)).tap(onClick)
        .height(if (compact) 46.dp else 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(6.dp).fillMaxHeight().background(tab))
        // the box to stamp
        Box(Modifier.padding(start = 8.dp).size(26.dp).tap {
            if (done) { c.write { reopen(t) }; return@tap }
            stampIt()
        }, contentAlignment = Alignment.Center) {
            val ink = C.ink.copy(alpha = .55f); val red = C.stamp
            Canvas(Modifier.size(20.dp)) {
                drawRoundRect(ink, Offset.Zero, size, CornerRadius(3.dp.toPx()), style = Stroke(1.6.dp.toPx()))
                if (done || stamp.value > .5f) {
                    drawLine(red, Offset(size.width * .2f, size.height * .55f), Offset(size.width * .45f, size.height * .8f), 2.6.dp.toPx())
                    drawLine(red, Offset(size.width * .45f, size.height * .8f), Offset(size.width * .9f, size.height * .15f), 2.6.dp.toPx())
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = 8.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.frog == b.today) { Pic("ic_frog", 16.dp); Spacer(Modifier.width(4.dp)) }
                if (t.trip) { Pic("ic_suitcase", 16.dp); Spacer(Modifier.width(4.dp)) }
                Text(t.title, style = T.bodyB.copy(fontSize = if (compact) 14.sp else 15.sp, textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) C.mute else C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val m = meta(b, t, showDay)
            if (m.isNotEmpty()) Text(m, style = T.mono.copy(fontSize = 11.sp, color = if (overdue) C.bad else C.mute), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // urgency marks in the corner
        if (t.open && (t.urgent || t.important)) Text(if (t.urgent && t.important) "!!" else "!", style = T.bodyB.copy(color = if (t.urgent) C.bad else C.gold), modifier = Modifier.padding(end = 10.dp))
    }
    // the red stamp across the slip
    if (stamp.value > 0f) Text(tr("ИСПОЛНЕНО", "DONE"), style = T.h3.copy(color = C.stamp, letterSpacing = 3.sp),
        modifier = Modifier.rotate(-6f).scale(1.6f - .6f * stamp.value).alpha(stamp.value).border(2.dp, C.stamp, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 1.dp))
    }
}
