package app.deskling.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.BuildConfig
import app.deskling.container
import app.deskling.data.Cal
import app.deskling.data.Folder
import app.deskling.data.Settings
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Ev
import app.deskling.domain.tr
import app.deskling.ui.art.Ico
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.theme.C
import app.deskling.ui.components.lerp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import app.deskling.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/** Where a launch opens: a demo/screenshot intent, «Share → Контора», the shortcut, a reminder. */
object Start {
    var tab = 0
    var open by mutableStateOf<String?>(null)
    var capture by mutableStateOf<String?>(null)
}

/** A page over the tabs. */
sealed class Screen {
    data class TaskEdit(val id: Long = 0, val day: Long = 0, val folder: Long = 0, val text: String = "", val sheet: String? = null) : Screen()
    data class FolderPage(val id: Long) : Screen()
    data class FolderEdit(val id: Long = 0) : Screen()
    data class MemberPage(val key: String) : Screen()
    data object Briefing : Screen()
    data object Review : Screen()
    data object Shop : Screen()
    data object Settings : Screen()
    data object Routine : Screen()
    data object Staff : Screen()
    data class ShelfPage(val id: String) : Screen()
}

class Nav {
    var tab by mutableIntStateOf(0)
    /** The tabs: 0 Сегодня, 1 Дела, 2 Время, 3 Контора. Legacy: the Стол tool: 0 trays, 1 board, 2 timesheet, 3 month. */
    var tool by mutableIntStateOf(0)
    /** The Дела tab's list. */
    var list by mutableStateOf("today")
    /** The «Дела» view: 0 list, 1 trays, 2 board, 3 month, 4 timesheet. */
    var view by mutableIntStateOf(0)
    /** The board's folder, 0 = all. */
    var boardFolder by mutableStateOf(0L)
    /** The folder picked on the lists of «Дела», −1 = all (#19: a task jotted down there goes into it). */
    var listFolder by mutableStateOf(-1L)
    /** The folder a new task starts in: the one in sight on «Дела». */
    val addFolder: Long get() = when { tab != 1 -> 0L; view == 0 && listFolder > 0 -> listFolder; view == 2 -> boardFolder; else -> 0L }
    val stack = mutableStateListOf<Screen>()
    /** The capture sheet, with text to start from. */
    var capture by mutableStateOf<String?>(null)
    /** The report shelf. */
    var share by mutableStateOf(false)
    /** Open «Что засекаем?» on the Время tab (a screenshot route). */
    var timePick by mutableStateOf(false)
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
    fun replace(s: Screen) { pop(); push(s) }
}

private data class All(val t: List<Task>, val f: List<Folder>, val sp: List<app.deskling.data.Spent>, val m: List<app.deskling.data.Memo>)

@Composable
fun Root(s: Settings) {
    val c = LocalContext.current.container
    val ctx = LocalContext.current
    val all by remember { combine(c.dao.tasks(), c.dao.folders(), c.dao.spents(), c.dao.memos()) { t, f, sp, m -> All(t, f, sp, m) } }.collectAsState(initial = null)
    val q = all ?: return
    // the minute hand: the office follows the time even with nothing written
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); tick++ } }
    // the phone calendar's meetings, for the Табель (only when switched on and allowed)
    var events by remember { mutableStateOf<Map<Long, List<Ev>>>(emptyMap()) }
    LaunchedEffect(s.routine.calendar, c.clock(), tick / 30) {
        events = if (s.routine.calendar && Cal.allowed(ctx)) withContext(Dispatchers.IO) { Cal.events(ctx, c.clock() - 7, c.clock() + 45) } else emptyMap()
    }
    val b = remember(s, q, tick, events) { Book(q.t, q.f, s, c.clock(), c.minute(), events, q.sp, c.nowMs(), q.m) }
    val nav = remember { Nav().apply { tab = Start.tab } }
    var note by remember { mutableStateOf<app.deskling.Note?>(null) }
    // a newer word replaces the one on screen; one that can be taken back stays longer
    LaunchedEffect(Unit) { c.news.collectLatest { note = it; delay(if (it.undo != null) 5000 else 2600); note = null } }
    LaunchedEffect(Start.open, Start.capture) {
        Start.capture?.let { nav.capture = it; Start.capture = null }
        when (val o = Start.open) {
            null -> {}
            "shop" -> nav.push(Screen.Shop); "settings" -> nav.push(Screen.Settings); "routine" -> nav.push(Screen.Routine)
            "staff" -> nav.push(Screen.Staff); "brief" -> nav.push(Screen.Briefing); "review" -> nav.push(Screen.Review); "share" -> nav.share = true; "capture" -> nav.capture = ""; "time" -> { nav.stack.clear(); nav.tab = 2 }; "timepick" -> { nav.tab = 2; nav.timePick = true }
            else -> when {
                o.startsWith("task:") -> o.drop(5).split(":").let { p -> nav.push(Screen.TaskEdit(p[0].toLongOrNull() ?: 0, sheet = p.getOrNull(1))) }
                o.startsWith("folder:") -> nav.push(Screen.FolderPage(o.drop(7).toLongOrNull() ?: q.f.firstOrNull()?.id ?: 0))
                o.startsWith("member:") -> nav.push(Screen.MemberPage(o.drop(7)))
                o.startsWith("tool:") -> { nav.tab = 1; nav.view = (o.drop(5).toIntOrNull() ?: 0) + 1 }
                o.startsWith("list:") -> { nav.tab = if (o.drop(5) == "today") 0 else 1; nav.view = 0 }
                o.startsWith("capture:") -> nav.capture = o.drop(8)
            }
        }
        Start.open = null
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).statusBarsPadding()) {
                when (nav.tab) {
                    0 -> app.deskling.ui.home.TodayScreen(b, nav)
                    1 -> app.deskling.ui.home.AllTasksScreen(b, nav)
                    2 -> app.deskling.ui.time.TimeScreen(b, nav)
                    else -> app.deskling.ui.home.OfficeScreen(b, nav)
                }
            }
            // the stopwatch, while it runs, on every tab but its own
            if (nav.tab == 1 || nav.tab == 3) app.deskling.ui.time.TimerBar(b, nav)
            // the one way to write something down, always in the same place
            if (nav.tab < 2) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).shadow(4.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))
                .background(C.card).clickable { nav.push(Screen.TaskEdit(folder = nav.addFolder)) }.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(C.stamp), contentAlignment = Alignment.Center) { Icon(Icons.PLUS, Color.White, 18.dp) }
                val into = b.folderById[nav.addFolder]?.title
                Text(if (into != null) tr("Записать дело в папку $into…", "Jot down a task in $into…") else tr("Записать дело…", "Jot down a task…"), style = T.body.copy(color = C.mute),
                    modifier = Modifier.padding(start = 12.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Dock(nav.tab, b.inbox.size, b.running != null) { nav.tab = it }
        }
        for (scr in nav.stack) Box(Modifier.fillMaxSize()) {
            when (scr) {
                is Screen.TaskEdit -> app.deskling.ui.tasks.TaskPage(scr, b, nav)
                is Screen.FolderPage -> app.deskling.ui.tasks.FolderPage(scr.id, b, nav)
                is Screen.FolderEdit -> app.deskling.ui.tasks.FolderEditPage(scr.id, b, nav)
                is Screen.MemberPage -> app.deskling.ui.staff.MemberPage(scr.key, b, nav)
                Screen.Briefing -> app.deskling.ui.brief.BriefingPage(b, nav)
                Screen.Review -> app.deskling.ui.brief.ReviewPage(b, nav)
                Screen.Shop -> app.deskling.ui.more.ShopPage(b, nav)
                Screen.Settings -> app.deskling.ui.more.SettingsPage(b, nav)
                Screen.Routine -> app.deskling.ui.more.RoutinePage(b, nav)
                Screen.Staff -> app.deskling.ui.staff.StaffPage(b, nav)
                is Screen.ShelfPage -> app.deskling.ui.home.ShelfPage(scr.id, b, nav)
            }
        }
        // «Записать» from anywhere (the shortcut, «Поделиться», the demo) opens a new task card, with the text if there is one
        LaunchedEffect(nav.capture) { nav.capture?.let { text -> nav.push(Screen.TaskEdit(text = text)); nav.capture = null } }
        if (nav.share) app.deskling.ui.share.ShareSheet(b) { nav.share = false }
        val shots = BuildConfig.SHOTS
        val busy = shots || nav.capture != null || nav.share
        val news = if (busy) null else app.deskling.ui.home.nextNews(b)
        if (news != null) app.deskling.ui.home.NewsSheet(news, b, nav)
        else if (!busy) introFor(nav.stack.lastOrNull(), nav.tab)?.takeIf { it.id !in s.seen }?.let { IntroSheet(it) }
        // the last shown stays drawn while it fades away
        var shown by remember { mutableStateOf<app.deskling.Note?>(null) }
        if (note != null) shown = note
        AnimatedVisibility(note != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp, start = 18.dp, end = 18.dp), enter = fadeIn(), exit = fadeOut()) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.ink).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(shown?.text ?: "", style = T.bodyB.copy(color = C.bg), modifier = Modifier.weight(1f).padding(vertical = 11.dp))
                shown?.undo?.let { u ->
                    Text(tr("Отменить", "Undo"), style = T.bodyB.copy(color = C.gold), modifier = Modifier.clip(RoundedCornerShape(10.dp))
                        .clickable { note = null; c.write { u() } }.padding(horizontal = 10.dp, vertical = 11.dp))
                }
            }
        }
    }
}

/** The bottom bar: four places, each a pixel thing and a word; the chosen one gets its colour as a short bar on top. */
@Composable
private fun Dock(sel: Int, inbox: Int, running: Boolean, onSel: (Int) -> Unit) {
    val tabs = listOf(Triple(tr("Сегодня", "Today"), "calendar", Color(0xFFB5413A)), Triple(tr("Дела", "Tasks"), "tray", Color(0xFFB8872E)),
        Triple(tr("Время", "Time"), "hourglass", Color(0xFF2F4A7A)), Triple(tr("Контора", "Office"), "desk", Color(0xFF2F6B4F)))
    Row(Modifier.fillMaxWidth().shadow(8.dp).background(C.card).navigationBarsPadding().padding(bottom = 4.dp)) {
        tabs.forEachIndexed { i, (label, ic, color) ->
            val on = i == sel
            Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) { onSel(i) }.drawBehind {
                if (on) drawRect(color, Offset(size.width * .3f, 0f), androidx.compose.ui.geometry.Size(size.width * .4f, 3.dp.toPx()))
            }.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Ico(ic, 28.dp, dim = !on)
                    if (i == 1 && inbox > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-3).dp).size(15.dp).clip(CircleShape).background(C.stamp), contentAlignment = Alignment.Center) {
                        Text("${minOf(inbox, 99)}", style = T.tiny.copy(color = Color.White, fontSize = 8.sp))
                    }
                    if (i == 2 && running) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp).size(10.dp).clip(CircleShape).background(C.ok))
                }
                Text(label, style = T.tiny.copy(color = if (on) C.ink else C.mute, fontSize = 11.sp))
            }
        }
    }
}
