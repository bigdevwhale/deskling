package app.deskling.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.deskling.R

/**
 * Colour tokens of the oak-hollow office: cream paper, the green of the banker's lamp for action, stamp-pad red for «done»,
 * ink blue for notes, gold for paperclips, oak wood. [frame] is the ink line around paper things.
 */
class Pal(
    val dark: Boolean, val bg: Color, val card: Color, val card2: Color, val ink: Color, val mute: Color, val line: Color, val track: Color,
    val acc: Color, val accInk: Color, val accSoft: Color, val ok: Color, val okSoft: Color, val gold: Color, val goldSoft: Color, val bad: Color,
    val heat: List<Color>, val shadow: Color, val frame: Color, val wood: Color, val wood2: Color, val stamp: Color, val blue: Color, val cork: Color,
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

// warm paper: cream page, cards like letter paper, ink a soft brown-black, shadows of warm wood
val Light = Pal(false, c(0xF5EEE1), c(0xFFFCF6), c(0xF9F3E8), c(0x2E2721), c(0x8A7E70), c(0xE8DECD), c(0xEDE5D7),
    c(0x2F6B4F), c(0xFFFFFF), c(0xDCEADA), c(0x3F7F5A), c(0xE0EEDB), c(0xB8872E), c(0xF5E9CB), c(0xB5413A),
    listOf(c(0xE3DCCD), c(0xC9DDC9), c(0x93BFA0), c(0x5C9474), c(0x2F6B4F)), Color(0x22704A28), c(0xDCD2C0), c(0x8A5A34), c(0x6B4426),
    c(0xB5413A), c(0x2F4A7A), c(0xC69A63))

val Dark = Pal(true, c(0x121816), c(0x1D2421), c(0x252D29), c(0xE8ECE6), c(0x97A19B), c(0x33403A), c(0x2C3632),
    c(0x6FB892), c(0x0E1A13), c(0x223A2D), c(0x76B583), c(0x22352A), c(0xE8B252), c(0x3E3119), c(0xE8705E),
    listOf(c(0x302921), c(0x2F4637), c(0x3F6B50), c(0x5C9474), c(0x8CC7A4)), Color(0x55000000), c(0x55463A), c(0x5A3B22), c(0x3E2816),
    c(0xE8705E), c(0x8FA9DA), c(0x7A5A36))

/** The palette in use; switched by the theme setting before the tree is drawn. */
object C {
    @Volatile var p: Pal = Light
    val dark get() = p.dark
    val bg get() = p.bg; val card get() = p.card; val card2 get() = p.card2; val ink get() = p.ink; val mute get() = p.mute
    val line get() = p.line; val track get() = p.track; val acc get() = p.acc; val accInk get() = p.accInk; val accSoft get() = p.accSoft
    val ok get() = p.ok; val okSoft get() = p.okSoft; val gold get() = p.gold; val goldSoft get() = p.goldSoft; val bad get() = p.bad
    val heat get() = p.heat; val shadow get() = p.shadow; val frame get() = p.frame; val wood get() = p.wood; val wood2 get() = p.wood2
    val stamp get() = p.stamp; val blue get() = p.blue; val cork get() = p.cork
}

val Nunito = FontFamily(Font(R.font.nunito_regular, FontWeight.Normal), Font(R.font.nunito_semibold, FontWeight.SemiBold), Font(R.font.nunito_bold, FontWeight.Bold), Font(R.font.nunito_bold, FontWeight.ExtraBold))
/** Ledger headings. */
val Serif = FontFamily(Font(R.font.pt_serif_regular, FontWeight.Normal), Font(R.font.pt_serif_bold, FontWeight.Bold))
/** Typewritten labels: dates, numbers on slips. */
val Mono = FontFamily(Font(R.font.pt_mono, FontWeight.Normal))
/** Handwriting for notes and the staff's words. */
val Hand = FontFamily(Font(R.font.caveat_medium, FontWeight.Normal), Font(R.font.caveat_bold, FontWeight.Bold))

object T {
    val title get() = TextStyle(fontFamily = Mono, fontSize = 24.sp, lineHeight = 30.sp, color = C.ink)
    val h2 get() = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp, color = C.ink)
    val h3 get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp, color = C.ink)
    val body get() = TextStyle(fontFamily = Nunito, fontSize = 15.sp, lineHeight = 21.sp, color = C.ink)
    val bodyB get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp, color = C.ink)
    val small get() = TextStyle(fontFamily = Nunito, fontSize = 13.sp, lineHeight = 17.sp, color = C.mute)
    val smallB get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp, color = C.ink)
    val tiny get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, color = C.mute)
    val sec get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp, letterSpacing = .8.sp, color = C.mute)
    val num get() = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, color = C.ink)
    val numS get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 19.sp, color = C.ink)
    val big get() = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 46.sp, color = C.ink)
    val btn get() = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    val mono get() = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 15.sp, color = C.mute)
    val hand get() = TextStyle(fontFamily = Hand, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 24.sp, color = C.ink)
    val handS get() = TextStyle(fontFamily = Hand, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 20.sp, color = C.ink)
}

@Composable
fun DeskTheme(dark: Boolean, content: @Composable () -> Unit) {
    C.p = if (dark) Dark else Light
    val p = C.p
    val scheme = if (dark) darkColorScheme(primary = p.acc, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink)
    else lightColorScheme(primary = p.acc, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink)
    MaterialTheme(colorScheme = scheme, content = content)
}
