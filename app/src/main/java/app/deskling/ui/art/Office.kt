package app.deskling.ui.art

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.deskling.BuildConfig
import app.deskling.domain.Book
import app.deskling.domain.Decors
import app.deskling.domain.Grow
import app.deskling.domain.Member
import app.deskling.domain.Mood
import app.deskling.domain.Rand
import app.deskling.ui.components.tap
import kotlin.math.roundToInt
import kotlin.math.sin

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

    fun sky(min: Int): List<Color> = when (min / 60) {
        in 5..7 -> listOf(Color(0xFFF6B98A), Color(0xFFF9DDB1))
        in 8..16 -> listOf(Color(0xFF7DB6E8), Color(0xFFCDE6F4))
        in 17..20 -> listOf(Color(0xFFE58C6A), Color(0xFF6E5A9A))
        else -> listOf(Color(0xFF151A36), Color(0xFF2C3558))
    }
    fun dark(min: Int) = min >= 21 * 60 || min < 6 * 60
}

/** The office ratio when the art is missing. */
private const val RATIO = 1.5f

/**
 * The office in the hollow oak: the sky in the round window, the room, the things bought, the work on the desk
 * (a dusty pile of overdue papers, the frog, a suitcase before a trip), the eggs of staff still to come on the pigeonholes,
 * and the staff in their spots: working, cheering, asleep after hours (all but the Watchman with his lantern).
 */
@Composable
fun Office(b: Book, modifier: Modifier = Modifier, onMember: (Member) -> Unit = {}, onEgg: (Member) -> Unit = {}, onPile: () -> Unit = {}) {
    val ctx = LocalContext.current
    val room = Art.get(ctx, "room_bg")
    val still = BuildConfig.SHOTS
    val t by rememberInfiniteTransition(label = "sky").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val dark = Room.dark(b.nowMin)
    BoxWithConstraints(modifier) {
        val ratio = room?.let { it.height.toFloat() / it.width } ?: RATIO
        val w = minOf(maxWidth.value, maxHeight.value / ratio); val h = w * ratio
        val x0 = (maxWidth.value - w) / 2; val y0 = (maxHeight.value - h) / 2
        Box(Modifier.offset(x0.dp, y0.dp).size(w.dp, h.dp)) {
            Canvas(Modifier.fillMaxSize().clipToBounds()) {
                val wl = size.width * Room.WL; val wt = size.height * Room.WT; val wr = size.width * Room.WR; val wb = size.height * Room.WB
                clipRect(wl, wt, wr, wb) {
                    drawRect(Brush.verticalGradient(Room.sky(b.nowMin), wt, wb))
                    if (dark) {
                        val r = Rand(11)
                        repeat(30) {
                            val sx = wl + r.next() * (wr - wl); val sy = wt + r.next() * (wb - wt) * .7f; val ph = r.next()
                            val a = if (still) .8f else (.4f + .6f * ((sin((t + ph) * 6.283f) + 1) / 2))
                            drawCircle(Color.White.copy(alpha = a), 1.4f * density, Offset(sx, sy))
                        }
                        drawCircle(Color(0xFFF4EBC8), size.width * .035f, Offset(wl + (wr - wl) * .72f, wt + (wb - wt) * .22f))
                    } else {
                        val span = (wr - wl) * 1.6f
                        val cx = wl - span * .3f + (if (still) .55f else t) * span; val cy = wt + (wb - wt) * .25f
                        drawCircle(Color.White.copy(alpha = .85f), size.width * .045f, Offset(cx, cy))
                        drawCircle(Color.White.copy(alpha = .85f), size.width * .035f, Offset(cx + size.width * .045f, cy + size.height * .008f))
                        drawCircle(Color.White.copy(alpha = .85f), size.width * .03f, Offset(cx - size.width * .04f, cy + size.height * .01f))
                    }
                    // the town across the street: roofs, chimneys and, at night, lit windows
                    val roof = if (dark) Color(0xFF232742) else Color(0xFF8FA3B8)
                    val rr = Rand(4); var x = wl
                    while (x < wr) {
                        val bw = (wr - wl) * (.14f + rr.next() * .12f); val bh = (wb - wt) * (.18f + rr.next() * .2f)
                        drawRect(roof, Offset(x, wb - bh), Size(bw, bh))
                        if (rr.next() > .5f) drawRect(roof, Offset(x + bw * .6f, wb - bh - (wb - wt) * .05f), Size(bw * .12f, (wb - wt) * .05f))
                        if (dark) repeat(2) { k -> if (rr.next() > .4f) drawRect(Color(0xFFFFD27A), Offset(x + bw * (.25f + k * .35f), wb - bh * .6f), Size(bw * .12f, bh * .14f)) }
                        x += bw + (wr - wl) * .01f
                    }
                }
                if (room != null) drawImage(room, IntOffset.Zero, IntSize(room.width, room.height), IntOffset.Zero, IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
                if (dark) drawRect(Color(0xFF0A1030).copy(alpha = .3f))
            }
            // decorations: the ones against the wall first, then the floor
            Decors.all.filter { it.id in b.s.items }.sortedBy { if (it.back) 0 else 1 }.forEach { d -> Thing("decor_${d.id}", w, h, d.x, d.y, d.w) }
            // the work on the desk
            val pile = b.overdueList.size
            if (pile > 0) Thing(if (pile >= 4) "prop_stack_l" else "prop_stack_s", w, h, .40f, .55f, if (pile >= 4) .1f else .09f, Modifier.tap(onPile))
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
                val mood = if (dark && m.kind.id != "watchman") Mood.ASLEEP else b.mood(m)
                val mod = Modifier.offset((w * sp.x - size / 2).dp, (h * sp.y - size).dp).tap { onMember(m) }
                Box(mod.size(size.dp)) {
                    if (m.stage >= Grow.GLOW) Glow(size.dp)
                    Creature(m.kind.id, frameOf(m.stage, mood), size.dp, shiny = m.shiny, phase = i * .23f, flip = sp.flip)
                }
            }
        }
    }
}

/** A picture placed by its bottom centre ([x], [y] of the room) and width ([fw] of the room's width). */
@Composable
private fun Thing(name: String, w: Float, h: Float, x: Float, y: Float, fw: Float, modifier: Modifier = Modifier) {
    val img = Art.get(LocalContext.current, name)
    val dw = w * fw; val dh = img?.let { dw * it.height / it.width } ?: dw
    Pic(name, dw.dp, modifier.offset((w * x - dw / 2).dp, (h * y - dh).dp).size(dw.dp, dh.dp))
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
