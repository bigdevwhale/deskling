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
import app.deskling.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    data class TaskEdit(val id: Long = 0, val day: Long = 0, val folder: Long = 0, val text: String = "") : Screen()
    data class FolderPage(val id: Long) : Screen()
    data class FolderEdit(val id: Long = 0) : Screen()
    data class MemberPage(val key: String) : Screen()
    data object Briefing : Screen()
    data object Review : Screen()
    data object Shop : Screen()
    data object Settings : Screen()
    data object Routine : Screen()
}

class Nav {
    var tab by mutableIntStateOf(0)
    /** The Стол tab's tool: 0 trays, 1 board, 2 timesheet, 3 month. */
    var tool by mutableIntStateOf(0)
    /** The Дела tab's list. */
    var list by mutableStateOf("today")
    /** The board's folder, 0 = all. */
    var boardFolder by mutableStateOf(0L)
    val stack = mutableStateListOf<Screen>()
    /** The capture sheet, with text to start from. */
    var capture by mutableStateOf<String?>(null)
    /** The report shelf. */
    var share by mutableStateOf(false)
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
    fun replace(s: Screen) { pop(); push(s) }
}

private data class All(val t: List<Task>, val f: List<Folder>)

@Composable
fun Root(s: Settings) {
    val c = LocalContext.current.container
    val ctx = LocalContext.current
    val all by remember { combine(c.dao.tasks(), c.dao.folders()) { t, f -> All(t, f) } }.collectAsState(initial = null)
    val q = all ?: return
    // the minute hand: the office follows the time even with nothing written
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); tick++ } }
    // the phone calendar's meetings, for the Табель (only when switched on and allowed)
    var events by remember { mutableStateOf<Map<Long, List<Ev>>>(emptyMap()) }
    LaunchedEffect(s.routine.calendar, c.clock(), tick / 30) {
        events = if (s.routine.calendar && Cal.allowed(ctx)) withContext(Dispatchers.IO) { Cal.events(ctx, c.clock() - 7, c.clock() + 45) } else emptyMap()
    }
    val b = remember(s, q, tick, events) { Book(q.t, q.f, s, c.clock(), c.minute(), events) }
    val nav = remember { Nav().apply { tab = Start.tab } }
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { c.news.collect { note = it; delay(2600); note = null } }
    LaunchedEffect(Start.open, Start.capture) {
        Start.capture?.let { nav.capture = it; Start.capture = null }
        when (val o = Start.open) {
            null -> {}
            "shop" -> nav.push(Screen.Shop); "settings" -> nav.push(Screen.Settings); "routine" -> nav.push(Screen.Routine)
            "brief" -> nav.push(Screen.Briefing); "review" -> nav.push(Screen.Review); "share" -> nav.share = true; "capture" -> nav.capture = ""
            else -> when {
                o.startsWith("task:") -> nav.push(Screen.TaskEdit(o.drop(5).toLongOrNull() ?: 0))
                o.startsWith("folder:") -> nav.push(Screen.FolderPage(o.drop(7).toLongOrNull() ?: q.f.firstOrNull()?.id ?: 0))
                o.startsWith("member:") -> nav.push(Screen.MemberPage(o.drop(7)))
                o.startsWith("tool:") -> { nav.tab = 2; nav.tool = o.drop(5).toIntOrNull() ?: 0 }
                o.startsWith("list:") -> { nav.tab = 1; nav.list = o.drop(5) }
                o.startsWith("capture:") -> nav.capture = o.drop(8)
            }
        }
        Start.open = null
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).statusBarsPadding()) {
                when (nav.tab) {
                    0 -> app.deskling.ui.home.HomeScreen(b, nav)
                    1 -> app.deskling.ui.tasks.TasksScreen(b, nav)
                    2 -> app.deskling.ui.desk.DeskScreen(b, nav)
                    else -> app.deskling.ui.staff.StaffScreen(b, nav)
                }
            }
            Dock(nav.tab, b.inbox.size, { nav.tab = it }) { nav.capture = "" }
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
            }
        }
        nav.capture?.let { text -> app.deskling.ui.tasks.CaptureSheet(text, b, nav) { nav.capture = null } }
        if (nav.share) app.deskling.ui.share.ShareSheet(b) { nav.share = false }
        val shots = BuildConfig.SHOTS
        val busy = shots || nav.capture != null || nav.share
        val news = if (busy) null else app.deskling.ui.home.nextNews(b)
        if (news != null) app.deskling.ui.home.NewsSheet(news, b, nav)
        else if (!busy) introFor(nav.stack.lastOrNull(), nav.tab)?.takeIf { it.id !in s.seen }?.let { IntroSheet(it) }
        AnimatedVisibility(note != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp, start = 18.dp, end = 18.dp), enter = fadeIn(), exit = fadeOut()) {
            Text(note ?: "", style = T.bodyB.copy(color = C.bg), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.ink).padding(horizontal = 16.dp, vertical = 11.dp))
        }
    }
}

/**
 * The dock: the green leather edge of the desk with brass studs, the four places as pixel things on it;
 * in the middle a round inkwell button: «Записать» – tell the Secretary something.
 */
@Composable
private fun Dock(sel: Int, inbox: Int, onSel: (Int) -> Unit, onCapture: () -> Unit) {
    val tabs = listOf(tr("Контора", "Office") to "desk", tr("Дела", "Tasks") to "tray", tr("Стол", "Desk") to "board", tr("Штат", "Staff") to "stamp")
    val leather = Color(0xFF2F5D4A); val leather2 = Color(0xFF244A3B); val brass = Color(0xFFD9B26A); val ink = Color(0xFFF4ECDB)
    val navPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp).shadow(6.dp).drawBehind {
            drawRect(Color(0xFF6B4426))
            drawRect(leather, Offset(0f, 5.dp.toPx()), Size(size.width, size.height - 5.dp.toPx()))
            drawRect(leather2, Offset(0f, size.height - navPx), Size(size.width, navPx.toFloat()))
            // the gold tooling along the leather's edge, brass studs every so often
            drawLine(brass.copy(alpha = .7f), Offset(0f, 9.dp.toPx()), Offset(size.width, 9.dp.toPx()), 1.dp.toPx())
            var x = 10.dp.toPx(); while (x < size.width) { drawCircle(brass, 1.8.dp.toPx(), Offset(x, 5.dp.toPx())); x += 28.dp.toPx() }
        }.navigationBarsPadding().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
            tabs.forEachIndexed { i, (label, ic) ->
                if (i == 2) Spacer(Modifier.weight(1.1f))
                val on = i == sel
                Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) { onSel(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        Ico(ic, if (on) 36.dp else 30.dp, dim = !on)
                        if (i == 1 && inbox > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-2).dp).size(17.dp).clip(CircleShape).background(C.stamp), contentAlignment = Alignment.Center) {
                            Text("${minOf(inbox, 99)}", style = T.tiny.copy(color = Color.White, fontSize = 9.sp))
                        }
                    }
                    Text(label, style = T.tiny.copy(color = ink.copy(alpha = if (on) 1f else .6f), fontSize = 10.sp),
                        modifier = Modifier.padding(top = 1.dp).then(if (on) Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 5.dp) else Modifier.padding(horizontal = 5.dp)))
                }
            }
        }
        // the inkwell: tell the Secretary
        Column(Modifier.align(Alignment.TopCenter).offset(y = (-8).dp).clickable(remember { MutableInteractionSource() }, null, onClick = onCapture), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(64.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(Color(0xFF2B2A3A)).border(3.dp, brass, CircleShape).drawBehind {
                drawCircle(Color(0xFF3F4A7A), size.minDimension / 2 - 8.dp.toPx())
                drawCircle(Color(0x33FFFFFF), size.minDimension / 6, Offset(size.width * .38f, size.height * .36f))
            }, contentAlignment = Alignment.Center) { Icon(Icons.EDIT, Color(0xFFF4ECDB), 26.dp) }
            Text(tr("Записать", "Jot down"), style = T.tiny.copy(color = ink, fontSize = 10.sp))
        }
    }
}
