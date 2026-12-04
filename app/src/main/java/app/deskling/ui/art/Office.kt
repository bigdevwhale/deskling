package app.deskling.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deskling.BuildConfig
import app.deskling.container
import app.deskling.domain.Book
import app.deskling.domain.Decors
import app.deskling.domain.Grow
import app.deskling.domain.Lang
import app.deskling.domain.Member
import app.deskling.domain.Mood
import app.deskling.domain.Rand
import app.deskling.domain.dayShort
import app.deskling.domain.hm
import app.deskling.domain.monthShort
import app.deskling.domain.tr
import app.deskling.ui.components.tap
import app.deskling.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Where the staff stand in the office: x of the feet, y of the feet, size – fractions of the room's width/height (size of the width). */
data class Spot(val x: Float, val y: Float, val size: Float, val flip: Boolean = false)

object Room {
    /** Before the desk (the Secretary's), the desk top, by the card catalogue, by the bookcase, the window sill twice, on top of the catalogue, the front of the floor twice. */
    val spots = listOf(
        Spot(.50f, .885f, .34f), Spot(.27f, .548f, .14f), Spot(.12f, .70f, .2f), Spot(.88f, .70f, .2f, flip = true),
        Spot(.42f, .372f, .12f), Spot(.58f, .372f, .12f, flip = true), Spot(.12f, .307f, .12f),
        Spot(.21f, .985f, .19f), Spot(.79f, .985f, .19f, flip = true),
    )
    /** The window: left, top, right, bottom as fractions of the room's width and height. */
    const val WL = .358f; const val WT = .102f; const val WR = .641f; const val WB = .343f
    /** The face of the wall clock on the left: centre (of the width, of the height) and radius (of the width). */
    const val CX = .195f; const val CY = .168f; const val CR = .036f
    /** The tear-off calendar between the clock and the window: its centre and width (of the room's width), its top (of the height). */
    const val KX = .305f; const val KT = .165f; const val KW = .07f

    fun sky(min: Int): List<Color> = when (min / 60) {
        in 5..7 -> listOf(Color(0xFFF6B98A), Color(0xFFF9DDB1))
        in 8..16 -> listOf(Color(0xFF7DB6E8), Color(0xFFCDE6F4))
        in 17..20 -> listOf(Color(0xFFE58C6A), Color(0xFF6E5A9A))
        else -> listOf(Color(0xFF151A36), Color(0xFF2C3558))
    }
    fun dark(min: Int) = min >= 21 * 60 || min < 6 * 60
}

/** The weather outside the window (#20): the same all day, by the season. */
enum class Weather { CLEAR, RAIN, SNOW, LEAVES;
    companion object {
        fun of(day: Long): Weather {
            val m = LocalDate.ofEpochDay(day).monthValue
            val r = Rand(day.toInt() * 7 + 3).next()
            return when (m) {
                12, 1, 2 -> if (r < .6f) SNOW else CLEAR
                9, 10, 11 -> if (r < .3f) RAIN else if (r < .7f) LEAVES else CLEAR
                3 -> if (r < .25f) SNOW else if (r < .45f) RAIN else CLEAR
                else -> if (r < .25f) RAIN else CLEAR
            }
        }
    }
}

/** The office ratio when the art is missing. */
private const val RATIO = 1.5f

/**
 * The office in the hollow oak: the sky and the weather in the window, the clock on the wall telling the time, the tear-off calendar,
 * the room, the things bought (some of them answer a tap: the lamp goes on and off, the globe spins, the radio plays, the samovar steams),
 * the work on the desk (a dusty pile of overdue papers, the frog, a suitcase before a trip), the eggs of staff still to come on the pigeonholes,
 * and the staff in their spots: working, cheering, now and then hopping or turning round, asleep after hours (all but the Watchman).
 */
@Composable
fun Office(b: Book, modifier: Modifier = Modifier, onMember: (Member) -> Unit = {}, onEgg: (Member) -> Unit = {}, onPile: () -> Unit = {}) {
    val ctx = LocalContext.current
    val c = ctx.container
    val room = Art.get(ctx, "room_bg")
    val still = BuildConfig.SHOTS
    val t by rememberInfiniteTransition(label = "sky").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val fall by rememberInfiniteTransition(label = "fall").animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "f")
    val birds by rememberInfiniteTransition(label = "birds").animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart), label = "b")
    val dark = Room.dark(b.nowMin)
    val weather = Weather.of(b.today)
    val owned = b.s.items
    val lit = "lamp" in owned && b.s.lamp
    val scope = rememberCoroutineScope()
    val spin = remember { Animatable(0f) }
    var radio by rememberSaveable { mutableStateOf(false) }
    // one of the staff now and then hops or turns round
    val now by rememberUpdatedState(b)
    var hopper by remember { mutableIntStateOf(-1) }
    val hop = remember { Animatable(0f) }
    val turned = remember { mutableStateMapOf<Int, Boolean>() }
    if (!still) LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(4500, 10000))
            val n = minOf(now.onStage.size, Room.spots.size)
            if (n == 0 || Room.dark(now.nowMin)) continue
            val i = Random.nextInt(n)
            hopper = i
            hop.animateTo(1f, tween(170, easing = FastOutSlowInEasing)); hop.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
            if (Random.nextInt(3) == 0) turned[i] = !(turned[i] ?: false)
            hopper = -1
        }
    }
    BoxWithConstraints(modifier) {
        val ratio = room?.let { it.height.toFloat() / it.width } ?: RATIO
        val w = minOf(maxWidth.value, maxHeight.value / ratio); val h = w * ratio
        val x0 = (maxWidth.value - w) / 2; val y0 = (maxHeight.value - h) / 2
        Box(Modifier.offset(x0.dp, y0.dp).size(w.dp, h.dp)) {
            Canvas(Modifier.fillMaxSize().clipToBounds()) {
                val wl = size.width * Room.WL; val wt = size.height * Room.WT; val wr = size.width * Room.WR; val wb = size.height * Room.WB
                clipRect(wl, wt, wr, wb) {
                    drawRect(Brush.verticalGradient(Room.sky(b.nowMin), wt, wb))
                    if (weather == Weather.RAIN || (weather == Weather.SNOW && !dark)) drawRect(Color(0xFF7A8494).copy(alpha = if (weather == Weather.RAIN) .45f else .25f))
                    if (dark) {
                        val r = Rand(11)
                        repeat(30) {
                            val sx = wl + r.next() * (wr - wl); val sy = wt + r.next() * (wb - wt) * .7f; val ph = r.next()
                            val a = if (still) .8f else (.4f + .6f * ((sin((t + ph) * 6.283f) + 1) / 2))
                            if (weather != Weather.RAIN) drawCircle(Color.White.copy(alpha = a), 1.4f * density, Offset(sx, sy))
                        }
                        drawCircle(Color(0xFFF4EBC8), size.width * .035f, Offset(wl + (wr - wl) * .72f, wt + (wb - wt) * .22f))
                    } else {
                        val span = (wr - wl) * 1.6f
                        val cx = wl - span * .3f + (if (still) .55f else t) * span; val cy = wt + (wb - wt) * .25f
                        val cloud = if (weather == Weather.RAIN) Color(0xFFB9C0CC) else Color.White
                        drawCircle(cloud.copy(alpha = .85f), size.width * .045f, Offset(cx, cy))
                        drawCircle(cloud.copy(alpha = .85f), size.width * .035f, Offset(cx + size.width * .045f, cy + size.height * .008f))
                        drawCircle(cloud.copy(alpha = .85f), size.width * .03f, Offset(cx - size.width * .04f, cy + size.height * .01f))
                        // two birds crossing now and then
                        if (weather == Weather.CLEAR && !still && birds < .35f) {
                            val bx = wl + (birds / .35f) * (wr - wl) * 1.2f - (wr - wl) * .1f
                            val flap = sin(birds * 260f) * size.width * .006f
                            listOf(0f to 0f, -.06f to .03f).forEach { (dx, dy) -> bird(Offset(bx + dx * (wr - wl), wt + (wb - wt) * (.32f + dy)), size.width * .014f, flap) }
                        }
                    }
                    // the town across the street: roofs, chimneys and, at night, lit windows
                    val roof = if (dark) Color(0xFF232742) else Color(0xFF8FA3B8)
                    val rr = Rand(4); var x = wl
                    while (x < wr) {
                        val bw = (wr - wl) * (.14f + rr.next() * .12f); val bh = (wb - wt) * (.18f + rr.next() * .2f)
                        drawRect(roof, Offset(x, wb - bh), Size(bw, bh))
                        if (weather == Weather.SNOW) drawRect(Color.White.copy(alpha = .85f), Offset(x, wb - bh), Size(bw, (wb - wt) * .018f))
                        if (rr.next() > .5f) drawRect(roof, Offset(x + bw * .6f, wb - bh - (wb - wt) * .05f), Size(bw * .12f, (wb - wt) * .05f))
                        if (dark) repeat(2) { k -> if (rr.next() > .4f) drawRect(Color(0xFFFFD27A), Offset(x + bw * (.25f + k * .35f), wb - bh * .6f), Size(bw * .12f, bh * .14f)) }
                        x += bw + (wr - wl) * .01f
                    }
                    // the weather falling past the window
                    val f = if (still) .4f else fall
                    when (weather) {
                        Weather.SNOW -> { val r = Rand(21); repeat(36) {
                            val px = r.next(); val ph = r.next(); val sp = .6f + r.next() * .6f
                            val y = ((ph + f * sp) % 1f); val sx = wl + (wr - wl) * px + sin((y + ph) * 12f) * size.width * .006f
                            drawCircle(Color.White.copy(alpha = .9f), (1.1f + r.next() * 1.3f) * density, Offset(sx, wt + (wb - wt) * y)) } }
                        Weather.RAIN -> { val r = Rand(31); repeat(40) {
                            val px = r.next(); val ph = r.next(); val y = (ph + f * 4f) % 1f
                            val p = Offset(wl + (wr - wl) * px, wt + (wb - wt) * y)
                            drawLine(Color(0xFFDCE6F2).copy(alpha = .6f), p, p + Offset(-size.width * .006f, size.height * .018f), 1.2f * density) } }
                        Weather.LEAVES -> { val r = Rand(41); repeat(7) {
                            val px = r.next(); val ph = r.next(); val y = (ph + f * (.5f + r.next() * .3f)) % 1f
                            val sx = wl + (wr - wl) * px + sin((y + ph) * 9f) * size.width * .02f
                            val col = listOf(Color(0xFFD9822B), Color(0xFFC0502E), Color(0xFFE0B03A))[it % 3]
                            drawOval(col, Offset(sx, wt + (wb - wt) * y), Size(size.width * .012f, size.width * .007f)) } }
                        Weather.CLEAR -> {}
                    }
                }
                if (room != null) drawImage(room, IntOffset.Zero, IntSize(room.width, room.height), IntOffset.Zero, IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
                // the wall clock tells the time
                if (room != null) hands(Offset(size.width * Room.CX, size.height * Room.CY), size.width * Room.CR, b.nowMin)
                if (dark) drawRect(Color(0xFF0A1030).copy(alpha = if (lit) .26f else .4f))
            }
            // the tear-off calendar: today's date; a tap tells the next holiday
            WallCalendar(b, w, h, Modifier.tap { c.say(calendarWord(b)) })
            // decorations: the ones against the wall first, then the floor; some answer a tap
            Decors.all.filter { it.id in owned }.sortedBy { if (it.back) 0 else 1 }.forEach { d ->
                val act: (() -> Unit)? = when (d.id) {
                    "lamp" -> { { c.write { settings.update { it.copy(lamp = !it.lamp) } }; c.say(if (b.s.lamp) tr("Лампа погашена", "The lamp is out") else tr("Лампа зажжена", "The lamp is lit")) } }
                    "globe" -> { { scope.launch { spin.snapTo(0f); spin.animateTo(1f, tween(1800, easing = FastOutSlowInEasing)) }; c.say(globeWord()) } }
                    "radio" -> { { radio = !radio; c.say(if (radio) tr("Радио тихонько играет вальс", "The radio plays a quiet waltz") else tr("Радио выключено", "The radio is off")) } }
                    "clock" -> { { c.say(tr("Часы бьют: ${hm(b.nowMin)}", "The clock strikes: ${hm(b.nowMin)}")) } }
                    "samovar" -> { { c.say(tr("Самовар горячий – чаю?", "The samovar is hot – some tea?")) } }
                    else -> null
                }
                val turn = if (d.id == "globe" && spin.value in .001f..0.999f) cos(spin.value * PI.toFloat() * 8f).let { if (abs(it) < .15f) .15f else it } else 1f
                Thing("decor_${d.id}", w, h, d.x, d.y, d.w, (if (act != null) Modifier.tap(act) else Modifier).graphicsLayer { scaleX = turn })
            }
            // the light of the lamp, the steam of the samovar, the radio's notes
            val lampTop = topOf(ctx, "decor_lamp", w, h, .548f, .07f)
            val samovarTop = topOf(ctx, "decor_samovar", w, h, .372f, .065f)
            val radioTop = topOf(ctx, "decor_radio", w, h, .372f, .065f)
            Canvas(Modifier.fillMaxSize()) {
                val k = size.width / w
                if (lit) {
                    val p = Offset(size.width * .36f, (lampTop + w * .02f) * k)
                    val r = size.width * (if (dark) .26f else .16f)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD98A).copy(alpha = if (dark) .45f else .3f), Color(0x00FFD98A)), p, r), r, p)
                }
                val f = if (still) .3f else fall
                if ("samovar" in owned) repeat(3) { i ->
                    val y = (f * 2f + i / 3f) % 1f
                    val p = Offset(size.width * (.67f + sin((y + i) * 7f) * .008f), (samovarTop - y * w * .07f) * k)
                    drawCircle(Color.White.copy(alpha = (1f - y) * .35f), size.width * (.006f + y * .01f), p)
                }
                if ("radio" in owned && radio) repeat(3) { i ->
                    val y = (f * 2.5f + i / 3f) % 1f
                    note(Offset(size.width * (.335f + .02f * sin((y + i) * 5f)), (radioTop - y * w * .09f) * k), size.width * .008f, Color(0xFF3A2A18).copy(alpha = 1f - y))
                }
            }
            // the work on the desk
            val pile = b.overdueList.size
            // the pile lies clear of the lamp, before the bell, so a tap on either finds the one meant
            if (pile > 0) Thing(if (pile >= 4) "prop_stack_l" else "prop_stack_s", w, h, .47f, .55f, if (pile >= 4) .1f else .09f, Modifier.tap(onPile))
            // the lamp answers a tap on its shade and the wall just above it too: a bigger target than the little picture
            if ("lamp" in owned) Box(Modifier.offset((w * .325f).dp, (h * .475f).dp).size((w * .075f).dp, (h * .05f).dp).tap {
                c.write { settings.update { it.copy(lamp = !it.lamp) } }; c.say(if (b.s.lamp) tr("Лампа погашена", "The lamp is out") else tr("Лампа зажжена", "The lamp is lit"))
            })
            b.tripNear?.let { Thing("prop_suitcase", w, h, .74f, .72f, .11f) }
            if (b.frog?.open == true) Thing("ic_frog", w, h, .345f, .548f, .05f)
            // the eggs of staff still to come, on top of the pigeonholes
            b.posts.filter { !it.hatched }.forEachIndexed { i, m ->
                Thing(eggOf(m.kind.id), w, h, .845f + i * .03f, .272f, .03f, Modifier.tap { onEgg(m) })
            }
            // the staff, back to front
            b.onStage.take(Room.spots.size).mapIndexed { i, m -> i to m }.sortedBy { Room.spots[it.first].y }.forEach { (i, m) ->
                val sp = Room.spots[i]
                val size = w * sp.size * stageScale(m.stage)
                val mood = if (dark && m.kind.id != "watchman" && m.kind.id != "nightguard") Mood.ASLEEP else b.mood(m)
                val up = if (i == hopper) hop.value * size * .12f else 0f
                val mod = Modifier.offset((w * sp.x - size / 2).dp, (h * sp.y - size - up).dp).tap { onMember(m) }
                Box(mod.size(size.dp)) {
                    if (m.stage >= Grow.GLOW) Glow(size.dp)
                    Creature(m.kind.id, frameOf(m.stage, mood), size.dp, shiny = m.shiny, phase = i * .23f, flip = sp.flip != (turned[i] ?: false))
                }
            }
        }
    }
}

/** The top of a picture placed by its bottom at [y] of the room and [fw] of its width wide, in dp. */
private fun topOf(ctx: android.content.Context, name: String, w: Float, h: Float, y: Float, fw: Float): Float {
    val img = Art.get(ctx, name); val dw = w * fw
    return h * y - (img?.let { dw * it.height / it.width } ?: dw)
}

/** The clock's hands at [c], [r] long, showing [min] minutes after midnight. */
private fun DrawScope.hands(c: Offset, r: Float, min: Int) {
    val ink = Color(0xFF2A1E14)
    fun at(deg: Float, len: Float) = c + Offset(sin(deg * PI.toFloat() / 180f) * len, -cos(deg * PI.toFloat() / 180f) * len)
    val hour = ((min / 60) % 12 + (min % 60) / 60f) * 30f
    drawLine(ink, c, at(hour, r * .52f), r * .13f, StrokeCap.Round)
    drawLine(ink, c, at((min % 60) * 6f, r * .8f), r * .08f, StrokeCap.Round)
    drawCircle(Color(0xFFB8872E), r * .1f, c)
}

/** A bird in the sky: two little wings. */
private fun DrawScope.bird(p: Offset, s: Float, flap: Float) {
    val ink = Color(0xFF2E3440)
    drawLine(ink, p, p + Offset(-s, -s * .5f + flap), s * .25f, StrokeCap.Round)
    drawLine(ink, p, p + Offset(s, -s * .5f + flap), s * .25f, StrokeCap.Round)
}

/** A music note: a head and a stem. */
private fun DrawScope.note(p: Offset, s: Float, col: Color) {
    drawOval(col, p - Offset(s, s * .7f), Size(s * 2f, s * 1.4f))
    drawLine(col, p + Offset(s * .9f, 0f), p + Offset(s * .9f, -s * 3.2f), s * .35f)
}

/** The tear-off calendar on the wall: the month on a red band, the day large; red on a holiday or a day off. */
@Composable
private fun WallCalendar(b: Book, w: Float, h: Float, modifier: Modifier) {
    val d = LocalDate.ofEpochDay(b.today)
    val cw = w * Room.KW
    val red = Holidays.on(d) != null || !b.workday(b.today)
    Column(Modifier.offset((w * Room.KX - cw / 2).dp, (h * Room.KT).dp).then(modifier).size(cw.dp, (cw * 1.15f).dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFFBF6EA)),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(monthShort(d.monthValue), style = T.tiny.copy(color = Color.White, fontSize = (cw * .2f).sp, lineHeight = (cw * .24f).sp), textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.fillMaxWidth().background(Color(0xFFB5413A)))
        Text("${d.dayOfMonth}", style = T.tiny.copy(color = if (red) Color(0xFFB5413A) else Color(0xFF1F262B), fontSize = (cw * .42f).sp, lineHeight = (cw * .46f).sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Text(dayShort(d.dayOfWeek.value - 1), style = T.tiny.copy(color = Color(0xFF6B6B6B), fontSize = (cw * .17f).sp, lineHeight = (cw * .2f).sp), maxLines = 1,
            modifier = Modifier.padding(bottom = 1.dp))
    }
}

/** Holidays for the wall calendar: the official ones of the country the language suggests, and a few well loved. */
object Holidays {
    private val ru = mapOf("01-01" to "Новый год", "01-07" to "Рождество", "02-14" to "День святого Валентина", "02-23" to "День защитника Отечества",
        "03-08" to "Международный женский день", "04-01" to "День смеха", "05-01" to "Праздник Весны и Труда", "05-09" to "День Победы",
        "06-12" to "День России", "09-01" to "День знаний", "11-04" to "День народного единства", "12-31" to "Канун Нового года")
    private val en = mapOf("01-01" to "New Year's Day", "02-14" to "Valentine's Day", "04-01" to "April Fools' Day", "10-31" to "Halloween",
        "12-24" to "Christmas Eve", "12-25" to "Christmas Day", "12-31" to "New Year's Eve")
    private fun key(d: LocalDate) = "%02d-%02d".format(d.monthValue, d.dayOfMonth)
    fun on(d: LocalDate): String? = (if (Lang.ru) ru else en)[key(d)]
    /** The next holiday from [d] on: its day and name. */
    fun next(d: LocalDate): Pair<LocalDate, String> = (0L..366L).asSequence().map { d.plusDays(it) }.mapNotNull { x -> on(x)?.let { x to it } }.first()
}

private fun calendarWord(b: Book): String {
    val d = LocalDate.ofEpochDay(b.today)
    val wd = listOf(tr("понедельник", "Monday"), tr("вторник", "Tuesday"), tr("среда", "Wednesday"), tr("четверг", "Thursday"), tr("пятница", "Friday"),
        tr("суббота", "Saturday"), tr("воскресенье", "Sunday"))[d.dayOfWeek.value - 1]
    val date = app.deskling.domain.fmtDay(b.today)
    val (hd, name) = Holidays.next(d)
    val n = d.until(hd, java.time.temporal.ChronoUnit.DAYS)
    val rest = if (b.workday(b.today)) "" else tr(" Сегодня выходной.", " A day off today.")
    return wd.replaceFirstChar { it.uppercase() } + ", " + date + "." + rest + " " + when (n) {
        0L -> tr("Сегодня – $name!", "Today is $name!")
        1L -> tr("Завтра – $name.", "Tomorrow is $name.")
        else -> tr("До праздника «$name» – ", "$name is in ") + app.deskling.domain.count(n.toInt(), "день", "дня", "дней", "day", "days") + "."
    }
}

private fun globeWord(): String {
    val ru = listOf("Камчатка", "Исландия", "Патагония", "Мадагаскар", "Байкал", "Новая Зеландия", "Гренландия", "Перу", "Япония", "Марокко", "Норвегия", "Танзания")
    val en = listOf("Kamchatka", "Iceland", "Patagonia", "Madagascar", "Lake Baikal", "New Zealand", "Greenland", "Peru", "Japan", "Morocco", "Norway", "Tanzania")
    val i = Random.nextInt(ru.size)
    return tr("Глобус крутится… стоп! ${ru[i]}. Вот бы туда в отпуск!", "The globe spins… stop! ${en[i]}. A holiday there, maybe?")
}

/** A picture placed by its bottom centre ([x], [y] of the room) and width ([fw] of the room's width). */
@Composable
private fun Thing(name: String, w: Float, h: Float, x: Float, y: Float, fw: Float, modifier: Modifier = Modifier) {
    val img = Art.get(LocalContext.current, name)
    val dw = w * fw; val dh = img?.let { dw * it.height / it.width } ?: dw
    // the place first, then the tap: a tap put before the offset would stay at the room's corner
    Pic(name, dw.dp, Modifier.offset((w * x - dw / 2).dp, (h * y - dh).dp).size(dw.dp, dh.dp).then(modifier))
}

/** How big a member of staff looks: an intern small, a head of department full. */
fun stageScale(stage: Int): Float = when (stage) { -1 -> .55f; 0 -> .64f; 1 -> .78f; 2 -> .88f; 3 -> .95f; else -> 1f }

/** A spot size helper for lists. */
fun Dp.scaled(f: Float) = (value * f).dp

/** The golden glow and sparkles behind a member of staff of the high ranks. */
@Composable
fun Glow(size: Dp, modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "glow").animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "g")
    val time = if (BuildConfig.SHOTS) .3f else t
    Canvas(modifier.size(size)) {
        val c = Offset(this.size.width / 2, this.size.height * .6f)
        drawCircle(Brush.radialGradient(listOf(Color(0x66FFD45E), Color(0x00FFD45E)), c, this.size.width * .5f), this.size.width * .5f, c)
        repeat(6) { k ->
            val a = (k / 6f + time) * 6.283f
            val r = this.size.width * (.32f + .06f * sin(a * 2))
            val p = Offset(c.x + r * kotlin.math.cos(a), c.y + r * sin(a) * .7f)
            drawCircle(Color(0xFFFFE9A0).copy(alpha = .5f + .5f * sin(a * 3).coerceAtLeast(0f)), 2.5f * density, p)
        }
    }
}
