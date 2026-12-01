package app.deskling.ui.tasks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.domain.Book
import app.deskling.domain.dayShort
import app.deskling.domain.hm
import app.deskling.domain.monthName
import app.deskling.domain.monthShort
import app.deskling.domain.tr
import app.deskling.ui.art.Pic
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.tap
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A choice: a white tag lying on the page with a soft shadow, in the colour of what it means; chosen, it fills with a tint
 * of that colour, gets an outline and a tick. [icon] is a pixel picture from the art (ic_*, prop_*).
 */
@Composable
fun Pill(text: String, on: Boolean, color: Color = C.acc, icon: String? = null, onClick: () -> Unit) {
    val shadow = C.shadow
    Row(Modifier.drawBehind { drawRoundRect(shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(10.dp.toPx())) }
        .clip(RoundedCornerShape(10.dp)).background(if (on) lerpTint(color) else C.card)
        .border(if (on) 1.5.dp else 0.dp, if (on) color else Color.Transparent, RoundedCornerShape(10.dp))
        .tap(onClick).padding(start = if (icon != null) 6.dp else 12.dp, end = 12.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Pic(icon, 20.dp); Box(Modifier.width(5.dp)) }
        if (on && icon == null) { Icon(Icons.CHECK, color, 14.dp); Box(Modifier.width(4.dp)) }
        Text(text, style = T.small.copy(color = if (on) color else accentInk(color), fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold), maxLines = 1)
    }
}

/**
 * The seven days of the week in one row that always fits (#16): equal tags across the width, so Sunday is never
 * cut off on a narrow phone or with large fonts. [on] holds ISO weekdays 1..7.
 */
@Composable
fun Weekdays(on: Set<Int>, modifier: Modifier = Modifier, onToggle: (Int) -> Unit) {
    val shadow = C.shadow
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..7).forEach { d ->
            val sel = d in on
            Box(Modifier.weight(1f).height(36.dp).drawBehind { drawRoundRect(shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(10.dp.toPx())) }
                .clip(RoundedCornerShape(10.dp)).background(if (sel) lerpTint(C.acc) else C.card)
                .border(if (sel) 1.5.dp else 0.dp, if (sel) C.acc else Color.Transparent, RoundedCornerShape(10.dp))
                .tap { onToggle(d) }, contentAlignment = Alignment.Center) {
                Text(dayShort(d - 1), style = T.small.copy(color = if (sel) C.acc else if (d >= 6) C.mute else C.ink, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold),
                    maxLines = 1, overflow = TextOverflow.Clip)
            }
        }
    }
}

/**
 * A month of working days by date (#15), for shifts and a week that isn't always the same: a tap turns a date into
 * a working day or a day off. Dates changed from the usual week get a dot. [works] tells a day as it is now.
 */
@Composable
fun WorkMonth(today: Long, works: (Long) -> Boolean, usual: (Long) -> Boolean, label: (Long) -> String? = { null }, onToggle: (Long) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(today))) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).tap { month = month.minusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.BACK, C.ink, 16.dp) }
        Text(monthName(month.monthValue).replaceFirstChar { it.uppercase() } + if (month.year != LocalDate.ofEpochDay(today).year) " ${month.year}" else "",
            style = T.bodyB, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Box(Modifier.size(36.dp).clip(CircleShape).tap { month = month.plusMonths(1) }, contentAlignment = Alignment.Center) { Icon(Icons.NEXT, C.ink, 16.dp) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp)) {
        (0..6).forEach { i -> Text(dayShort(i), style = T.tiny.copy(color = C.mute), modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
    }
    val lead = month.atDay(1).dayOfWeek.value - 1
    val rows = (lead + month.lengthOfMonth() + 6) / 7
    for (r in 0 until rows) Row(Modifier.fillMaxWidth()) {
        for (k in 0..6) {
            val n = r * 7 + k - lead + 1
            Box(Modifier.weight(1f).height(40.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                if (n in 1..month.lengthOfMonth()) {
                    val d = month.atDay(n).toEpochDay()
                    val w = works(d)
                    Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(8.dp)).background(if (w) lerpTint(C.acc) else C.card2.copy(alpha = .5f))
                        .then(if (d == today) Modifier.border(1.5.dp, C.acc, RoundedCornerShape(8.dp)) else Modifier)
                        .tap { onToggle(d) }, contentAlignment = Alignment.Center) {
                        Text("$n", style = T.small.copy(color = if (w) C.acc else C.mute, fontWeight = if (w) FontWeight.Bold else FontWeight.Normal))
                        // the shift of the cycle in the corner: Д, Н, О (#23)
                        label(d)?.let { Text(it, style = T.tiny.copy(fontSize = 8.sp, color = if (w) C.acc else C.mute), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp)) }
                        if (w != usual(d)) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(5.dp).clip(CircleShape).background(C.gold))
                    }
                }
            }
        }
    }
}

private fun lerpTint(c: Color) = c.copy(alpha = .14f).compositeOverCard()
private fun Color.compositeOverCard(): Color { val b = C.card; val a = alpha
    return Color(red * a + b.red * (1 - a), green * a + b.green * (1 - a), blue * a + b.blue * (1 - a)) }
/** Plain choices stay ink; coloured ones (danger, gold, blue) keep a hint of their colour even unchosen. */
private fun accentInk(c: Color) = if (c == C.acc) C.ink else c

/** A choice with a picture and two lines, for the few big decisions in a sheet (when, what to do with an inbox slip). */
@Composable
fun Choice(icon: String, title: String, sub: String?, on: Boolean, modifier: Modifier = Modifier, color: Color = C.acc, onClick: () -> Unit) {
    val shadow = C.shadow
    Row(modifier.drawBehind { drawRoundRect(shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(12.dp.toPx())) }
        .clip(RoundedCornerShape(12.dp)).background(if (on) lerpTint(color) else C.card)
        .border(if (on) 1.5.dp else 0.dp, if (on) color else Color.Transparent, RoundedCornerShape(12.dp))
        .tap(onClick).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Pic(icon, 32.dp)
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, style = T.smallB.copy(color = if (on) color else accentInk(color)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = T.tiny, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Choices two to a row. */
@Composable
fun Choices(items: List<@Composable (Modifier) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { it(Modifier.weight(1f)) }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** A day as a little tear-off calendar page: the weekday on a band (red at the weekend), the date large; «сегодня»/«завтра» under it. */
@Composable
fun DayTile(b: Book, day: Long, on: Boolean, onClick: () -> Unit) {
    val d = LocalDate.ofEpochDay(day)
    val weekend = d.dayOfWeek.value >= 6
    val band = if (on) C.stamp else if (weekend) C.bad.copy(alpha = .55f) else C.mute.copy(alpha = .5f)
    val shadow = C.shadow
    Column(Modifier.width(52.dp).drawBehind { drawRoundRect(shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(8.dp.toPx())) }
        .clip(RoundedCornerShape(8.dp)).background(if (on) lerpTint(C.stamp) else C.card)
        .border(if (on) 1.5.dp else 0.dp, if (on) C.stamp else Color.Transparent, RoundedCornerShape(8.dp)).tap(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(dayShort(d.dayOfWeek.value - 1), style = T.tiny.copy(color = Color.White, fontSize = 10.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().background(band).padding(vertical = 1.dp))
        Text("${d.dayOfMonth}", style = T.num.copy(fontSize = 20.sp, color = if (on) C.stamp else C.ink))
        Text(when (day - b.today) { 0L -> tr("сегодня", "today"); 1L -> tr("завтра", "tmrw"); else -> monthShort(d.monthValue) }, style = T.tiny.copy(fontSize = 9.sp), modifier = Modifier.padding(bottom = 3.dp))
    }
}

/** A time as a little clock face with its hands, the time under it. [min] < 0 is «any time»: an empty face. */
@Composable
fun TimeTile(min: Int, on: Boolean, label: String? = null, onClick: () -> Unit) {
    val ink = if (on) C.stamp else C.ink; val face = C.card; val ring = if (on) C.stamp else C.mute
    val shadow = C.shadow
    Column(Modifier.width(52.dp).drawBehind { drawRoundRect(shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(8.dp.toPx())) }
        .clip(RoundedCornerShape(8.dp)).background(if (on) lerpTint(C.stamp) else C.card)
        .border(if (on) 1.5.dp else 0.dp, if (on) C.stamp else Color.Transparent, RoundedCornerShape(8.dp)).tap(onClick).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(26.dp)) {
            val r = size.minDimension / 2
            drawCircle(face, r); drawCircle(ring, r, style = Stroke(1.5.dp.toPx()))
            if (min >= 0) {
                val h = (min / 60 % 12 + min % 60 / 60f) / 12f * 2 * PI - PI / 2
                val m = (min % 60) / 60f * 2 * PI - PI / 2
                drawLine(ink, center, Offset(center.x + r * .5f * cos(h).toFloat(), center.y + r * .5f * sin(h).toFloat()), 2.dp.toPx(), StrokeCap.Round)
                drawLine(ink, center, Offset(center.x + r * .78f * cos(m).toFloat(), center.y + r * .78f * sin(m).toFloat()), 1.4.dp.toPx(), StrokeCap.Round)
            }
            drawCircle(ink, 1.6.dp.toPx())
        }
        Text(label ?: if (min >= 0) hm(min) else tr("любое", "any"), style = T.tiny.copy(color = if (on) C.stamp else C.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold))
    }
}

/** How long, as an hourglass with as much sand as the time asks for. */
@Composable
fun EstTile(min: Int, text: String, on: Boolean, onClick: () -> Unit) {
    val sand = C.gold; val glass = C.mute.copy(alpha = .6f); val shadow = C.shadow
    val f = when { min <= 0 -> 0f; min <= 15 -> .15f; min <= 30 -> .3f; min <= 60 -> .5f; min <= 120 -> .7f; min <= 240 -> .85f; else -> 1f }
    Column(Modifier.width(52.dp).drawBehind { drawRoundRect(shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(8.dp.toPx())) }
        .clip(RoundedCornerShape(8.dp)).background(if (on) lerpTint(C.gold) else C.card)
        .border(if (on) 1.5.dp else 0.dp, if (on) C.gold else Color.Transparent, RoundedCornerShape(8.dp)).tap(onClick).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(width = 18.dp, height = 26.dp)) {
            val w = size.width; val h = size.height
            val top = androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w / 2, h / 2); close() }
            val bot = androidx.compose.ui.graphics.Path().apply { moveTo(w / 2, h / 2); lineTo(w, h); lineTo(0f, h); close() }
            // the sand that has run through, at the bottom
            if (f > 0) { val sh = h / 2 * f; drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w / 2 - w / 2 * f, h - 0f); lineTo(w / 2 + w / 2 * f, h); lineTo(w / 2 + w / 2 * f * .2f, h - sh); lineTo(w / 2 - w / 2 * f * .2f, h - sh); close() }, sand)
                drawRect(sand, Offset(0f, h - 2.dp.toPx()), androidx.compose.ui.geometry.Size(w, 2.dp.toPx())) }
            drawPath(top, glass, style = Stroke(1.4.dp.toPx())); drawPath(bot, glass, style = Stroke(1.4.dp.toPx()))
        }
        Text(text, style = T.tiny.copy(color = if (on) C.gold else C.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

/** Shortcut for a little dot-ringed «other…» tile next to day and time tiles. */
@Composable
fun MoreTile(text: String, onClick: () -> Unit) {
    val shadow = C.shadow
    Box(Modifier.width(52.dp).size(width = 52.dp, height = 56.dp).drawBehind { drawRoundRect(shadow, Offset(0f, 1.5.dp.toPx()), size, CornerRadius(8.dp.toPx())) }
        .clip(RoundedCornerShape(8.dp)).background(C.card).tap(onClick), contentAlignment = Alignment.Center) {
        Text(text, style = T.tiny.copy(color = C.acc, fontWeight = FontWeight.Bold, fontSize = 11.sp), textAlign = TextAlign.Center)
    }
}


/** The shift's letter under a date: Д day, Н night, О sleeping off; nothing for a day off or with no cycle. */
fun shiftLetter(c: Char?): String? = when (c) { 'd' -> tr("Д", "D"); 'n' -> tr("Н", "N"); 's' -> tr("О", "S"); else -> null }

private fun shiftWord(c: Char) = when (c) { 'd' -> tr("день", "day"); 'n' -> tr("ночь", "night"); 's' -> tr("отсыпной", "sleep off"); else -> tr("выходной", "off") }

/**
 * A shift cycle instead of the week (#23): a ready one in a tap («день – ночь – отсыпной – выходной», «2 через 2», «сутки через трое»)
 * or one's own, a tile a day (a tap goes day → night → sleeping off → day off); then which of its days today is.
 * Nights and days both count as working days, the sleeping off and the day off don't. [onChange] gets the letters and the cycle's first day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftCycle(today: Long, shift: String, from: Long, onChange: (String, Long) -> Unit) {
    var open by remember { mutableStateOf(shift.isNotEmpty()) }
    Text(if (shift.isNotEmpty()) tr("Сменный график", "Shift work") else tr("Сменный график: день, ночь, отсыпной… ▾", "Shift work: day, night, sleep off… ▾"),
        style = T.smallB.copy(color = C.acc), modifier = Modifier.padding(top = 6.dp).tap { open = !open || shift.isNotEmpty() }.padding(vertical = 8.dp))
    if (!open) return
    // today's place in the cycle
    val at = if (shift.isEmpty()) 0 else Math.floorMod(today - from, shift.length.toLong()).toInt()
    val presets = listOf("dns-" to tr("день · ночь · отсыпной · выходной", "day · night · sleep off · off"), "dd--" to tr("2 через 2", "2 on, 2 off"),
        "d---" to tr("сутки через трое", "24 h on, 3 off"), "dddd---" to tr("4 через 3", "4 on, 3 off"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        presets.forEach { (k, name) -> Pill(name, shift == k) { onChange(k, today) } }
    }
    if (shift.isEmpty()) {
        Text(tr("Или соберите свой цикл:", "Or make your own cycle:"), style = T.tiny, modifier = Modifier.padding(top = 8.dp))
        Box(Modifier.padding(top = 4.dp)) { Pill(tr("+ свой цикл", "+ my own cycle"), false) { onChange("dn--", today) } }
        return
    }
    Text(tr("Цикл по дням (нажмите, чтобы сменить):", "The cycle, day by day (tap to change):"), style = T.tiny, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        shift.forEachIndexed { i, c ->
            val work = c == 'd' || c == 'n'
            Column(Modifier.size(width = 62.dp, height = 46.dp).clip(RoundedCornerShape(10.dp)).background(if (work) lerpTint(C.acc) else C.card2)
                .then(if (i == at) Modifier.border(1.5.dp, C.ink, RoundedCornerShape(10.dp)) else Modifier)
                .tap { val n = "dns-"[("dns-".indexOf(c) + 1) % 4]; onChange(shift.substring(0, i) + n + shift.substring(i + 1), from) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("${i + 1}", style = T.tiny.copy(color = C.mute))
                Text(shiftWord(c), style = T.tiny.copy(color = if (work) C.acc else C.ink, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Clip)
            }
        }
        if (shift.length < 14) Box(Modifier.size(width = 36.dp, height = 46.dp).clip(RoundedCornerShape(10.dp)).background(C.card).tap { onChange(shift + "-", from) }, contentAlignment = Alignment.Center) {
            Text("+", style = T.h3.copy(color = C.mute))
        }
        if (shift.length > 2) Box(Modifier.size(width = 36.dp, height = 46.dp).clip(RoundedCornerShape(10.dp)).background(C.card).tap { onChange(shift.dropLast(1), from) }, contentAlignment = Alignment.Center) {
            Text("−", style = T.h3.copy(color = C.mute))
        }
    }
    Text(tr("Сегодня у меня:", "Today is my:"), style = T.tiny, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        shift.forEachIndexed { i, c -> Pill("${i + 1} · ${shiftWord(c)}", i == at) { onChange(shift, today - i) } }
    }
    Text(tr("Смены «день» и «ночь» – рабочие дни, отсыпной и выходной – нет. Отдельные даты можно поправить в «График по датам».",
        "Day and night shifts are working days; sleeping off and days off aren't. Single dates can be changed under «By date»."),
        style = T.tiny, modifier = Modifier.padding(top = 8.dp))
    Text(tr("Вернуться к обычной неделе", "Back to the usual week"), style = T.smallB.copy(color = C.mute),
        modifier = Modifier.padding(top = 4.dp).tap { open = false; onChange("", 0) }.padding(vertical = 8.dp))
}
