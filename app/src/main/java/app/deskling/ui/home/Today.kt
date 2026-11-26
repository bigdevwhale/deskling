package app.deskling.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Say
import app.deskling.domain.fmtDay
import app.deskling.domain.tr
import app.deskling.domain.weekday
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Pic
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.Page
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Slip
import app.deskling.ui.tasks.Things
import app.deskling.ui.tasks.clerkOf
import app.deskling.ui.theme.C
import app.deskling.ui.theme.Mono
import app.deskling.ui.theme.Serif
import app.deskling.ui.theme.T
import app.deskling.ui.time.clock
import app.deskling.ui.time.rememberNow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ---------------- Сегодня ----------------

/**
 * «Сегодня» as a scene: the clerk of the task at hand behind the desk, saying one thing; on the desk one big card – the task to do now –
 * on top of the day's pile. Stamp it and the next card comes up; «потом» puts it under the pile. The rest of the pile opens on a tap.
 */
@Composable
fun TodayScreen(b: Book, nav: Nav) {
    var later by remember { mutableStateOf(listOf<Long>()) }
    var showPile by remember { mutableStateOf(false) }
    val list = b.todayList.sortedBy { t -> later.indexOf(t.id) + 1 }
    val top = list.firstOrNull()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(weekday(b.today).replaceFirstChar { it.uppercase() }, style = T.title)
                Text(fmtDay(b.today), style = T.small)
            }
            Box(Modifier.size(40.dp).clip(CircleShape).tap { nav.push(Screen.Settings) }, contentAlignment = Alignment.Center) { Icon(Icons.GEAR, C.mute, 22.dp) }
        }
        DeskScene(b, nav, top)
        if (top != null) key2(top.id) { NowCard(b, nav, top, pile = list.size - 1, onLater = { later = later - top.id + top.id }) }
        else EmptyDay(b)
        // the day's progress as stamps, and the pile
        val done = b.doneToday.size; val total = done + list.size
        if (total > 0) Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(minOf(total, 10)) { i ->
                    Box(Modifier.size(14.dp).clip(CircleShape).then(if (i < done) Modifier.background(C.stamp) else Modifier.border(1.5.dp, C.ink.copy(alpha = .22f), CircleShape)), contentAlignment = Alignment.Center) {
                        if (i < done) Icon(Icons.CHECK, Color.White, 9.dp)
                    }
                }
                Text("  " + tr("сделано $done из $total", "$done of $total done"), style = T.smallB.copy(color = C.mute))
            }
        }
        if (list.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(C.card2).tap { showPile = !showPile }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Pic("prop_stack_s", 26.dp)
                Text(tr("Ещё в стопке: ${list.size - 1}", "Still in the pile: ${list.size - 1}"), style = T.bodyB, modifier = Modifier.weight(1f).padding(start = 10.dp))
                Text(if (showPile) "▾" else "▸", style = T.bodyB.copy(color = C.mute))
            }
            if (showPile) Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list.drop(1).forEach { t -> Slip(b, t, compact = true, showDay = b.overdue(t)) { nav.push(Screen.TaskEdit(t.id)) } }
            }
        }
    }
}

@Composable private fun key2(k: Long, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

/** The wall, the edge of the desk, and the clerk of the task at hand behind it, with a word in a bubble. */
@Composable
private fun DeskScene(b: Book, nav: Nav, top: Task?) {
    val c = LocalContext.current.container
    val who = top?.let { clerkOf(b, it) } ?: "secretary"
    val r = b.running
    val now = rememberNow()
    val wall = C.card2; val wood = C.wood; val wood2 = C.wood2; val shadow = C.shadow; val card = C.card
    Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(176.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).drawBehind {
        drawRect(Brush.verticalGradient(listOf(wall, wall.copy(alpha = .5f))))
        // the desk's edge, a strip of oak
        val h = 30.dp.toPx()
        drawRect(wood, Offset(0f, size.height - h), Size(size.width, h))
        drawRect(wood2, Offset(0f, size.height - h), Size(size.width, 3.dp.toPx()))
    }) {
        Creature(who, when { top == null && b.doneToday.isNotEmpty() -> 4; r != null || top != null -> 3; b.night -> 5; else -> 2 }, 136.dp,
            Modifier.align(Alignment.BottomStart).offset(x = 8.dp, y = (-14).dp))
        Pic(if (r != null) "prop_hourglass" else "prop_stack_s", 40.dp, Modifier.align(Alignment.BottomEnd).offset(x = (-18).dp, y = (-20).dp))
        // the bubble
        Column(Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 12.dp).width(190.dp).drawBehind {
            drawRoundRect(shadow, Offset(0f, 2.dp.toPx()), size, CornerRadius(16.dp.toPx()))
            drawRoundRect(card, Offset.Zero, size, CornerRadius(16.dp.toPx()))
            drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(0f, size.height * .55f); lineTo(-10.dp.toPx(), size.height * .8f); lineTo(0f, size.height * .8f); close() }, card)
        }.tap { if (r != null) nav.tab = 2 else if (b.inbox.isNotEmpty()) nav.tab = 1 }.padding(horizontal = 12.dp, vertical = 9.dp)) {
            if (r != null) {
                Text(clock(now - r.start), style = T.h3.copy(fontFamily = Mono, color = C.acc))
                Text(app.deskling.ui.time.spentTitle(b, r), style = T.small.copy(color = C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tr("■ стоп", "■ stop"), style = T.smallB.copy(color = C.stamp), modifier = Modifier.padding(top = 2.dp).tap { c.write { stopTimer() } })
            } else Text(Say.g(word(b, top)), style = T.hand.copy(fontSize = 20.sp, lineHeight = 22.sp))
        }
    }
}

/** What the clerk says. */
private fun word(b: Book, top: Task?): String = when {
    top == null && b.doneToday.isNotEmpty() -> tr("Всё сделано! Можно выдохнуть.", "All done! Breathe out.")
    top == null -> tr("Свободный день. Запиши, если что-то вспомнится.", "A free day. Jot down anything that comes up.")
    top.frog == b.today -> tr("Начнём с трудного – потом будет легче.", "The hard one first – then it gets easier.")
    b.overdue(top) -> tr("Это со вчера. Закроем?", "This one's from before. Shall we finish it?")
    b.inbox.isNotEmpty() -> tr("И во входящих ждут ${b.inbox.size} – загляни в «Дела».", "And ${b.inbox.size} wait in the inbox – see «Tasks».")
    else -> tr("Вот, держи. По одному – так проще.", "Here you go. One at a time – it's easier.")
}

/**
 * The task at hand as a big sheet on top of the pile (the sheets under it peek out): its folder's tab, the title in large type,
 * the little things, and two buttons – the stopwatch and the stamp. Swipe right stamps it, left puts it under the pile.
 */
@Composable
private fun NowCard(b: Book, nav: Nav, t: Task, pile: Int, onLater: () -> Unit) {
    val c = LocalContext.current.container
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f) }
    val dx = remember { Animatable(0f) }
    val f = b.folderOf(t)
    val tint = f?.let { Color(0xFF000000 or it.color) } ?: C.acc
    val mine = b.runningFor(t)
    val now = rememberNow()
    fun stamp() = scope.launch {
        press.animateTo(1f, tween(280)); delay(450)
        c.complete(t); c.say(tr("Исполнено! +2 скрепки · ", "Done! +2 clips · ") + t.title)
    }
    val shadow = C.shadow; val card = C.card; val card2 = C.card2
    Box(Modifier.fillMaxWidth().padding(top = 0.dp)) {
        // the sheets under it
        if (pile >= 2) Box(Modifier.matchParentSize().padding(horizontal = 10.dp).offset(y = 10.dp).rotate(1.8f).clip(RoundedCornerShape(18.dp)).background(card2).border(1.dp, C.line, RoundedCornerShape(18.dp)))
        if (pile >= 1) Box(Modifier.matchParentSize().padding(horizontal = 5.dp).offset(y = 5.dp).rotate(-1.2f).clip(RoundedCornerShape(18.dp)).background(card).border(1.dp, C.line, RoundedCornerShape(18.dp)))
        Column(Modifier.fillMaxWidth().offset { IntOffset(dx.value.roundToInt(), 0) }.rotate(dx.value / 60f).pointerInput(t.id) {
            detectHorizontalDragGestures(onDragEnd = {
                scope.launch {
                    when {
                        dx.value > size.width * .3f -> { dx.animateTo(0f, tween(150)); stamp() }
                        dx.value < -size.width * .3f -> { dx.animateTo(-size.width.toFloat(), tween(160)); onLater(); dx.snapTo(0f) }
                        else -> dx.animateTo(0f, tween(180))
                    }
                }
            }, onDragCancel = { scope.launch { dx.animateTo(0f) } }) { _, d -> scope.launch { dx.snapTo(dx.value + d) } }
        }.drawBehind { drawRoundRect(shadow, Offset(0f, 3.dp.toPx()), size, CornerRadius(18.dp.toPx())) }
            .clip(RoundedCornerShape(18.dp)).background(card).drawBehind { drawRect(tint, Offset.Zero, Size(size.width, 6.dp.toPx())) }
            .tap { nav.push(Screen.TaskEdit(t.id)) }.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(f?.title ?: tr("Без папки", "No folder"), style = T.smallB.copy(color = tint), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                if (t.frog == b.today) Text(tr("трудное дело дня", "hardest task"), style = T.tiny.copy(color = Color.White), modifier = Modifier.clip(RoundedCornerShape(50)).background(C.ok).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            Text(t.title, style = T.title.copy(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 29.sp), maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp))
            Box(Modifier.padding(top = 4.dp)) { Things(b, t, showDay = false, overdue = b.overdue(t)) }
            if (t.note.isNotBlank()) Text(t.note, style = T.handS.copy(color = C.blue), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp)).background(if (mine) tint.copy(alpha = .15f) else C.card2)
                    .tap { if (mine) c.write { stopTimer() } else c.write { startTimer(t) } }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (mine) {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(C.stamp))
                        Text("  " + clock(now - b.running!!.start), style = T.bodyB.copy(fontFamily = Mono))
                    } else Text(tr("▶  засечь", "▶  time it"), style = T.bodyB.copy(color = C.ok))
                }
                Row(Modifier.weight(1.3f).height(50.dp).clip(RoundedCornerShape(14.dp)).background(C.stamp).tap { stamp() },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Pic("prop_stamper", 32.dp)
                    Text(tr("Исполнено", "Done"), style = T.btn.copy(color = Color.White), modifier = Modifier.padding(start = 6.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                if (pile > 0) Text(tr("↷ потом", "↷ later"), style = T.smallB.copy(color = C.mute), modifier = Modifier.tap(onLater))
                Text(tr("на завтра →", "tomorrow →"), style = T.smallB.copy(color = C.mute), modifier = Modifier.tap { c.write { moveTo(t, b.today + 1); say(tr("На завтра: ", "Tomorrow: ") + t.title) } })
            }
        }
        // the red impression while stamping
        if (press.value > 0f) Text(tr("ИСПОЛНЕНО", "DONE"), style = T.h2.copy(color = C.stamp, letterSpacing = 3.sp),
            modifier = Modifier.align(Alignment.Center).rotate(-10f).scale(1.8f - .8f * press.value).alpha(press.value)
                .border(3.dp, C.stamp, RoundedCornerShape(6.dp)).padding(horizontal = 14.dp, vertical = 4.dp))
    }
}

/** No task left for today: an empty desk and what was done. */
@Composable
private fun EmptyDay(b: Book) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.card).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (b.doneToday.isEmpty()) tr("На столе пусто", "The desk is clear") else tr("Стопка разобрана", "The pile is done"), style = T.h2)
        Text(if (b.doneToday.isEmpty()) tr("Запиши дело внизу – или отдохни.", "Jot something down below – or rest.")
            else tr("Сделано сегодня: ${b.doneToday.size}. Хорошая работа.", "Done today: ${b.doneToday.size}. Good work."), style = T.small, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

// ---------------- Дела: полки ----------------

class Shelf(val id: String, val title: String, val pic: String, val tasks: List<Task>)

fun shelves(b: Book) = listOf(
    Shelf("inbox", tr("Входящие", "Inbox"), "ic_tray", b.inbox),
    Shelf("today", tr("Сегодня", "Today"), "ic_calendar", b.todayList),
    Shelf("soon", tr("Скоро", "Upcoming"), "prop_letter", b.soon),
    Shelf("any", tr("Без даты", "Anytime"), "prop_folder", b.anytime),
    Shelf("wait", tr("Жду ответа", "Waiting for"), "prop_pigeon", b.waiting),
    Shelf("shelf", tr("Отложено", "Put off"), "prop_drawer", b.shelf),
    Shelf("someday", tr("Когда-нибудь", "Someday"), "prop_cork", b.someday),
    Shelf("done", tr("Сделано", "Done"), "prop_stamper", b.done.sortedByDescending { it.done }.take(100)),
)

/**
 * «Дела» as a wooden cabinet, all on one screen: on the top board the folders' pets stand with their name plates (a red tag says how many
 * tasks are open); on the boards below stand the shelves as things – the inbox tray, the calendar, the letter, the drawer – each with its count.
 * A tap opens it. Under the cabinet, the nearest thing coming up.
 */
@Composable
fun Shelves(b: Book, nav: Nav) {
    val wood = C.wood; val wood2 = C.wood2; val back = C.card2
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(top = 6.dp, bottom = 20.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(wood).padding(7.dp).clip(RoundedCornerShape(10.dp)).background(back)) {
            // the top board: the folders' pets
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                b.folders.filter { it.closed == 0L }.forEach { f ->
                    val tint = Color(0xFF000000 or f.color)
                    val n = b.inFolder(f).count { it.open }
                    val m = b.clerks.firstOrNull { it.folder?.id == f.id }
                    Column(Modifier.width(84.dp).tap { nav.push(Screen.FolderPage(f.id)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            if (m == null || m.hatched) Creature(f.species, if (m != null) app.deskling.ui.art.frameOf(m.stage, b.mood(m)) else 2, 74.dp, shiny = f.shiny)
                            else Pic(app.deskling.ui.art.eggOf(f.species), 54.dp, Modifier.padding(horizontal = 10.dp))
                            if (n > 0) Text("$n", style = T.tiny.copy(color = Color.White, fontSize = 11.sp), textAlign = TextAlign.Center,
                                modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape).background(tint).padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        // the name plate, in the folder's colour
                        Text(f.title, style = T.tiny.copy(color = Color.White, fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(tint).padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
                Column(Modifier.width(70.dp).height(92.dp).tap { nav.push(Screen.FolderEdit()) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(40.dp).clip(CircleShape).border(1.5.dp, C.mute.copy(alpha = .5f), CircleShape), contentAlignment = Alignment.Center) { Text("+", style = T.h2.copy(color = C.mute)) }
                    Text(tr("папка", "folder"), style = T.tiny, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Board(wood, wood2)
            // the boards below: the shelves as things, four to a board
            shelves(b).chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.Bottom) {
                    row.forEach { sh -> ShelfThing(sh, Modifier.weight(1f)) { nav.push(Screen.ShelfPage(sh.id)) } }
                }
                Board(wood, wood2)
            }
            Spacer(Modifier.height(8.dp))
        }
        // what comes next, in one line
        val next = (b.soon + b.anytime).take(3)
        if (next.isNotEmpty()) {
            Text(tr("БЛИЖАЙШЕЕ", "COMING UP"), style = T.sec, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { next.forEach { t -> Slip(b, t, compact = true) { nav.push(Screen.TaskEdit(t.id)) } } }
        }
    }
}

/** A board of the cabinet: a strip of oak with a lighter edge and a shadow under it. */
@Composable
private fun Board(wood: Color, wood2: Color) {
    Box(Modifier.fillMaxWidth().height(12.dp).drawBehind {
        drawRect(wood, Offset.Zero, Size(size.width, 8.dp.toPx()))
        drawRect(wood2, Offset(0f, 0f), Size(size.width, 2.dp.toPx()))
        drawRect(Brush.verticalGradient(listOf(Color(0x33000000), Color.Transparent), 8.dp.toPx(), size.height), Offset(0f, 8.dp.toPx()), Size(size.width, 4.dp.toPx()))
    })
}

/** A shelf as a thing standing on a board: its picture, a tag with how many tasks, its name under it. */
@Composable
private fun ShelfThing(sh: Shelf, modifier: Modifier, onClick: () -> Unit) {
    val n = sh.tasks.size
    val hot = sh.id == "inbox" && n > 0
    Column(modifier.tap(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(sh.title, style = T.tiny.copy(color = if (n == 0) C.mute else C.ink, fontSize = 10.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp))
        Box(Modifier.padding(top = 2.dp)) {
            Pic(sh.pic, 54.dp, alpha = if (n == 0) .4f else 1f)
            if (n > 0 && sh.id != "done") Text("$n", style = T.tiny.copy(color = Color.White, fontSize = 11.sp), textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-2).dp).clip(CircleShape).background(if (hot) C.stamp else C.ink.copy(alpha = .75f)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
    }
}

/** One shelf, opened: its tasks as slips. */
@Composable
fun ShelfPage(id: String, b: Book, nav: Nav) {
    val sh = shelves(b).firstOrNull { it.id == id } ?: return
    Page(sh.title, { nav.pop() }) {
        if (sh.tasks.isEmpty()) Text(tr("Здесь пусто.", "Nothing here."), style = T.body.copy(color = C.mute), modifier = Modifier.padding(vertical = 24.dp))
        if (id == "inbox" && sh.tasks.isNotEmpty()) Text(tr("Разобрать по одному →", "Sort them one by one →"), style = T.smallB.copy(color = C.acc),
            modifier = Modifier.padding(bottom = 10.dp).tap { nav.push(Screen.Briefing) })
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sh.tasks.forEach { t -> Slip(b, t, compact = id == "done") { nav.push(Screen.TaskEdit(t.id)) } }
        }
    }
}

