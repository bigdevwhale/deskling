package app.deskling.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deskling.domain.Book
import app.deskling.domain.Repeat
import app.deskling.domain.fmtDayShort
import app.deskling.domain.tr
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Segments
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/**
 * How a task repeats (#9): the usual ones in a tap, and below them any rule – every N days/weeks/months/years,
 * chosen weekdays (every week or every few), a date of the month, the nth weekday of the month, or its first or
 * last working day. The next few days are shown before it's set.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.RepeatSheet(b: Book, current: String, from: Long, onPick: (String) -> Unit) {
    Text(tr("Повторять", "Repeat"), style = T.title)
    Text(tr("Когда дело сделано, следующее появится само.", "When it's done, the next one appears by itself."), style = T.small)
    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("", "d", "wd", "w", "2w", "m", "mw:1", "mw:-1", "y").forEach { r ->
            Pill(Repeat.name(r), current == r, icon = if (r.isEmpty()) null else "ic_scroll") { onPick(r) }
        }
    }
    // a rule of one's own
    val p = current.split(':')
    var mode by remember { mutableIntStateOf(when (p[0]) { "wk" -> 1; "md", "mn", "mw" -> 2; else -> 0 }) }
    var n by remember { mutableIntStateOf(if (p[0] == "n") p.getOrNull(1)?.toIntOrNull() ?: 2 else 2) }
    var unit by remember { mutableStateOf(if (p[0] == "n") p.getOrNull(2) ?: "d" else "d") }
    val days = remember { mutableStateListOf<Int>().apply {
        if (p[0] == "wk") addAll((if (p.size >= 3) p[2] else p.getOrNull(1).orEmpty()).split(',').mapNotNull { it.toIntOrNull() })
        else add(java.time.LocalDate.ofEpochDay(from).dayOfWeek.value)
    } }
    var weeks by remember { mutableIntStateOf(if (p[0] == "wk" && p.size >= 3) p[1].toIntOrNull() ?: 1 else 1) }
    val start = java.time.LocalDate.ofEpochDay(from)
    // in a month: on a date, on the nth weekday, or its first/last working day
    var monthKind by remember { mutableIntStateOf(when (p[0]) { "mn" -> 1; "mw" -> 2; else -> 0 }) }
    var date by remember { mutableIntStateOf(if (p[0] == "md") p.getOrNull(1)?.toIntOrNull() ?: start.dayOfMonth else start.dayOfMonth) }
    var nth by remember { mutableIntStateOf(if (p[0] == "mn") p.getOrNull(1)?.toIntOrNull() ?: 1 else ((start.dayOfMonth - 1) / 7 + 1).coerceAtMost(4)) }
    var dow by remember { mutableIntStateOf(if (p[0] == "mn") p.getOrNull(2)?.toIntOrNull() ?: 1 else start.dayOfWeek.value) }
    var edge by remember { mutableIntStateOf(if (p[0] == "mw") p.getOrNull(1)?.toIntOrNull() ?: 1 else 1) }

    Text(tr("Своё правило", "A rule of your own"), style = T.h3, modifier = Modifier.padding(top = 18.dp))
    Segments(listOf(tr("Каждые N", "Every N"), tr("Дни недели", "Weekdays"), tr("В месяц", "Monthly")), mode, Modifier.padding(vertical = 6.dp)) { mode = it }
    val dayNames = listOf(tr("пн", "Mon"), tr("вт", "Tue"), tr("ср", "Wed"), tr("чт", "Thu"), tr("пт", "Fri"), tr("сб", "Sat"), tr("вс", "Sun"))
    when (mode) {
        0 -> {
            Stepper(tr("Каждые", "Every"), "$n", { n = (n - 1).coerceAtLeast(1) }) { n = (n + 1).coerceAtMost(365) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("d" to tr("дней", "days"), "w" to tr("недель", "weeks"), "m" to tr("месяцев", "months"), "y" to tr("лет", "years")).forEach { (u, l) -> Pill(l, unit == u) { unit = u } }
            }
        }
        1 -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { d -> Pill(dayNames[d - 1], d in days) { if (d in days) { if (days.size > 1) days.remove(d) } else days.add(d) } }
            }
            Stepper(tr("Раз в", "Every"), if (weeks == 1) tr("неделю", "week") else tr("$weeks нед.", "$weeks weeks"), { weeks = (weeks - 1).coerceAtLeast(1) }) { weeks = (weeks + 1).coerceAtMost(8) }
        }
        else -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(tr("число", "a date"), tr("день недели", "a weekday"), tr("рабочий день", "a working day")).forEachIndexed { i, l -> Pill(l, monthKind == i) { monthKind = i } }
            }
            when (monthKind) {
                0 -> Stepper(tr("Число", "Date"), if (date < 0) tr("последнее", "last") else "$date",
                    { date = if (date < 0) 28 else (date - 1).coerceAtLeast(1) }) { date = if (date >= 31 || date < 0) -1 else date + 1 }
                1 -> {
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to tr("1-й", "1st"), 2 to tr("2-й", "2nd"), 3 to tr("3-й", "3rd"), 4 to tr("4-й", "4th"), -1 to tr("последний", "last")).forEach { (k, l) -> Pill(l, nth == k) { nth = k } }
                    }
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..7).forEach { d -> Pill(dayNames[d - 1], dow == d) { dow = d } }
                    }
                }
                else -> FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(tr("первый", "first"), edge > 0) { edge = 1 }; Pill(tr("последний", "last"), edge < 0) { edge = -1 }
                }
            }
        }
    }
    val code = when (mode) {
        0 -> "n:$n:$unit"
        1 -> days.sorted().joinToString(",").let { if (weeks > 1) "wk:$weeks:$it" else "wk:$it" }
        else -> when (monthKind) { 0 -> "md:$date"; 1 -> "mn:$nth:$dow"; else -> "mw:$edge" }
    }
    val first = Repeat.firstFrom(code, maxOf(from, b.today), b.r.workdays)
    val soon = Repeat.days(code, first, first, first + 800, b.r.workdays, limit = 4)
    Text(Repeat.name(code).replaceFirstChar { it.uppercase() } + if (soon.isNotEmpty()) tr(": ", ": ") + soon.joinToString(", ") { fmtDayShort(it) } + "…" else "",
        style = T.small.copy(color = C.ink), modifier = Modifier.padding(top = 10.dp))
    Spacer(Modifier.height(10.dp))
    Btn(tr("Повторять так", "Repeat like this"), Modifier.fillMaxWidth()) { onPick(code) }
}

@Composable
private fun Stepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, modifier = Modifier.weight(1f))
        Pill("−", false, onClick = minus)
        Text(value, style = T.bodyB, modifier = Modifier.padding(horizontal = 12.dp))
        Pill("+", false, onClick = plus)
    }
}
