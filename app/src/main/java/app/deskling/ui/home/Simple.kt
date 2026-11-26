package app.deskling.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Level
import app.deskling.domain.Quests
import app.deskling.domain.Say
import app.deskling.domain.fmtDay
import app.deskling.domain.minsShort
import app.deskling.domain.monthName
import app.deskling.domain.tr
import app.deskling.domain.weekday
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Ico
import app.deskling.ui.art.Mini
import app.deskling.ui.art.Office
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Slip
import app.deskling.ui.tasks.dayTitle
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate

// ---------------- Дела ----------------

/** The lists of «Дела», as sections of one page. */

/**
 * «Дела»: all the tasks on one page, in sections that fold (the inbox and what's coming open, the rest closed).
 * One switch on top changes the view: the list, the trays, the board, the month, the timesheet.
 */
@Composable
fun AllTasksScreen(b: Book, nav: Nav) {
    var pick by remember { mutableStateOf(false) }
    val views = listOf(tr("Полки", "Shelves"), tr("По важности", "By importance"), tr("Доска", "Board"), tr("Месяц", "Month"), tr("Свободные часы", "Free hours"))
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Дела", "Tasks"), style = T.title, modifier = Modifier.weight(1f))
            Row(Modifier.clip(RoundedCornerShape(50)).background(C.card).tap { pick = true }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(views[nav.view], style = T.smallB)
                Text("  ▾", style = T.small)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (nav.view) {
                0 -> Shelves(b, nav)
                // the views of «Дела»: 1 by importance, 2 the board, 3 the month, 4 the free hours (DeskView numbers them its own way)
                else -> app.deskling.ui.desk.DeskView(b, nav, when (nav.view) { 1 -> 0; 2 -> 1; 3 -> 3; else -> 2 })
            }
        }
    }
    if (pick) app.deskling.ui.components.Sheet({ pick = false }) {
        Text(tr("Как показать дела", "How to show the tasks"), style = T.h2)
        Spacer(Modifier.height(8.dp))
        listOf(Triple("ic_tray", views[0], tr("папки клиентов и полки: входящие, скоро, без даты…", "client folders and shelves: inbox, upcoming, anytime…")), Triple("prop_tray_hot", views[1], tr("что сделать сейчас, что запланировать, что поручить", "what to do now, plan, or hand off")),
            Triple("ic_board", views[2], tr("ждёт · в работе · готово", "to do · doing · done")), Triple("ic_calendar", views[3], tr("дела на календаре", "tasks on a calendar")),
            Triple("prop_candle", views[4], tr("сколько свободных часов и влезает ли план", "free hours and whether the plan fits"))).forEachIndexed { i, (ic, t, sub) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (i == nav.view) C.accSoft else Color.Transparent).tap { nav.view = i; pick = false }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                app.deskling.ui.art.Pic(ic, 34.dp)
                Column(Modifier.padding(start = 12.dp)) { Text(t, style = T.bodyB); Text(sub, style = T.small) }
            }
        }
    }
}

// ---------------- Контора ----------------

/** «Контора»: the game. The office with its staff, and the six doors under it. */
@Composable
fun OfficeScreen(b: Book, nav: Nav) {
    var quests by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Level.title(b.level), style = T.title)
                Text(tr("разряд ${b.level} · штат ${b.staff.count { it.hatched }}", "grade ${b.level} · staff ${b.staff.count { it.hatched }}"), style = T.small)
            }
            app.deskling.ui.art.Pic("ic_clip", 22.dp); Text(app.deskling.domain.fmt(b.clips), style = T.bodyB)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
            Office(b, Modifier.fillMaxSize(), onMember = { nav.push(Screen.MemberPage(it.key)) }, onEgg = { nav.push(Screen.MemberPage(it.key)) }, onPile = { nav.tab = 1 })
        }
        val doors = listOf(
            Triple("bell", tr("Летучка", "Briefing"), if (b.briefDue || b.inbox.isNotEmpty()) 1 else 0) to { nav.push(Screen.Briefing) },
            Triple("ledger", tr("Планёрка", "Review"), if (b.reviewDue) 1 else 0) to { nav.push(Screen.Review) },
            Triple("scroll", tr("Задания", "Tasks"), Quests.waiting(b)) to { quests = true },
            Triple("chest", tr("Лавка", "Shop"), 0) to { nav.push(Screen.Shop) },
            Triple("stamp", tr("Штат", "Staff"), 0) to { nav.push(Screen.Staff) },
            Triple("board", tr("Отчёт", "Report"), 0) to { nav.share = true },
        )
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            doors.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (d, go) ->
                        Box(Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card).tap(go).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Ico(d.first, 30.dp)
                                Text(d.second, style = T.smallB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (d.third > 0) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(10.dp).clip(CircleShape).background(C.stamp))
                        }
                    }
                }
            }
        }
    }
    if (quests) QuestsSheet(b) { quests = false }
}

