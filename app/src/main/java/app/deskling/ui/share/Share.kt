package app.deskling.ui.share

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.deskling.R
import app.deskling.domain.Book
import app.deskling.domain.Decors
import app.deskling.domain.Grow
import app.deskling.domain.Level
import app.deskling.domain.count
import app.deskling.domain.dayShort
import app.deskling.domain.fmt
import app.deskling.domain.fmt1
import app.deskling.domain.fmtDay
import app.deskling.domain.tr
import app.deskling.ui.art.Room
import app.deskling.ui.art.eggOf
import app.deskling.ui.art.frameOf
import app.deskling.ui.art.stageScale
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Segments
import app.deskling.ui.components.Sheet
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.temporal.IsoFields

/** The cards there is something for: the week's memo, the quarter's report, the office itself. */
fun cardsFor(b: Book): List<String> = buildList {
    if (b.doneIn(b.week - 7, b.today).isNotEmpty()) add("week")
    if (b.done.isNotEmpty()) add("quarter")
    add("office")
}

/** Draws the cards (1080×1350; a story puts the card on a tall green leather board). */
class Painter(private val ctx: Context, private val b: Book) {
    private val W = 1080; private val H = 1350
    private val serif: Typeface = ResourcesCompat.getFont(ctx, R.font.pt_serif_bold) ?: Typeface.SERIF
    private val serifR: Typeface = ResourcesCompat.getFont(ctx, R.font.pt_serif_regular) ?: Typeface.SERIF
    private val mono: Typeface = ResourcesCompat.getFont(ctx, R.font.pt_mono) ?: Typeface.MONOSPACE
    private val bold: Typeface = ResourcesCompat.getFont(ctx, R.font.nunito_bold) ?: Typeface.DEFAULT_BOLD
    private val hand: Typeface = ResourcesCompat.getFont(ctx, R.font.caveat_bold) ?: Typeface.DEFAULT
    private val ink = 0xFF2B2418.toInt(); private val mute = 0xFF85775F.toInt(); private val red = 0xFFB5413A.toInt(); private val green = 0xFF2F6B4F.toInt()
    private val paper = 0xFFFBF6E9.toInt(); private val blue = 0xFF2F4A7A.toInt()

    @SuppressLint("DiscouragedApi")
    private fun bmp(name: String): Bitmap? {
        val id = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
        return if (id == 0) null else BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inScaled = false })
    }
    private fun Canvas.pic(name: String, cx: Float, y: Float, h: Float) {
        val bm = bmp(name) ?: return
        val w = h * bm.width / bm.height
        drawBitmap(bm, null, RectF(cx - w / 2, y - h, cx + w / 2, y), Paint().apply { isFilterBitmap = true })
    }
    private fun Canvas.text(s: String, x: Float, y: Float, size: Float, color: Int, face: Typeface, align: Paint.Align = Paint.Align.LEFT) =
        drawText(s, x, y, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = face; textAlign = align })

    /** Oak desk, a sheet of office paper with ruled lines and a red margin, the letterhead. */
    private fun frame(c: Canvas, title: String, sub: String) {
        c.drawColor(0xFF6B4426.toInt())
        val r = java.util.Random(3); val p = Paint().apply { color = 0x14000000 }
        repeat(160) { val y = r.nextFloat() * H; c.drawRect(0f, y, W.toFloat(), y + 2 + r.nextFloat() * 3, p) }
        c.save(); c.rotate(-.8f, W / 2f, H / 2f)
        c.drawRect(RectF(60f, 50f, W - 60f, H - 50f), Paint().apply { color = 0x55000000 })
        c.drawRect(RectF(52f, 40f, W - 68f, H - 62f), Paint().apply { color = paper })
        val line = Paint().apply { color = 0x2A2F4A7A }
        var y = 300f; while (y < H - 120) { c.drawRect(52f, y, W - 68f, y + 2f, line); y += 58f }
        c.drawRect(150f, 40f, 153f, H - 62f, Paint().apply { color = 0x55B5413A })
        c.text(title, W / 2f, 160f, 74f, ink, serif, Paint.Align.CENTER)
        c.text(sub, W / 2f, 225f, 36f, mute, serifR, Paint.Align.CENTER)
        c.restore()
        c.pic("ic_clip", 100f, 150f, 150f)
        c.text(tr("КОНТОРА · DESKLING", "DESKLING"), W / 2f, H - 18f, 30f, 0xFFF3E7C9.toInt(), mono, Paint.Align.CENTER)
    }

    /** A rubber stamp impression across the corner. */
    private fun stamp(c: Canvas, s: String, x: Float, y: Float, color: Int = red) {
        c.save(); c.rotate(-12f, x, y)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 58f; this.color = color; typeface = mono; textAlign = Paint.Align.CENTER; alpha = 210 }
        val w = p.measureText(s) + 60
        c.drawRoundRect(RectF(x - w / 2, y - 62, x + w / 2, y + 22), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 7f; this.color = color; alpha = 210 })
        c.drawText(s, x, y, p)
        c.restore()
    }

    fun render(key: String, story: Boolean = false): Bitmap {
        val card = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(card)
        when (key) { "week" -> week(c); "quarter" -> quarter(c); else -> office(c) }
        if (!story) return card
        val out = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val s = Canvas(out)
        s.drawColor(0xFF2F5D4A.toInt())
        val r = java.util.Random(9); val p = Paint().apply { color = 0x10FFFFFF }
        repeat(1400) { val x = r.nextFloat() * 1080; val y = r.nextFloat() * 1920; s.drawRect(x, y, x + 3, y + 3, p) }
        s.drawRect(RectF(30f, 30f, 1050f, 1890f), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = 0xFFD9B26A.toInt() })
        s.text(tr("КОНТОРА", "DESKLING"), 540f, 190f, 70f, 0xFFF3E7C9.toInt(), serif, Paint.Align.CENTER)
        s.text(tr("зверьки-секретари для рабочих дел", "little office creatures for your work"), 540f, 254f, 46f, 0xFFD9B26A.toInt(), hand, Paint.Align.CENTER)
        s.drawBitmap(card, null, RectF(70f, 340f, 1010f, 340f + 940f * 1350 / 1080), Paint().apply { isFilterBitmap = true })
        return out
    }

    private fun row(c: Canvas, y: Float, k: String, v: String) {
        c.text(k, 180f, y, 44f, ink, serifR)
        c.text(v, W - 120f, y, 48f, blue, serif, Paint.Align.RIGHT)
    }

    /** The week as a memo: what was done, by day, with the honest days stamped. */
    private fun week(c: Canvas) {
        val w0 = if (b.doneIn(b.week, b.today).isEmpty()) b.week - 7 else b.week
        val l = b.doneIn(w0, w0 + 6)
        frame(c, tr("Служебная записка", "Memo"), tr("неделя с ${fmtDay(w0)}", "week of ${fmtDay(w0)}"))
        row(c, 330f, tr("Сделано дел", "Tasks done"), fmt(l.size))
        row(c, 388f, tr("Часов работы", "Hours of work"), fmt1(l.sumOf { b.est(it) } / 60.0))
        row(c, 446f, tr("Трудных – первыми", "Hardest first"), fmt(l.count { b.frogEaten(it) }))
        row(c, 504f, tr("Честных дней", "Honest days"), fmt(b.honest.count { it in w0..w0 + 6 }))
        row(c, 562f, tr("Домой вовремя", "Home on time"), fmt(b.onTime.count { it in w0..w0 + 6 }))
        // the days as columns of stamped slips
        val max = maxOf(1, (0..6).maxOf { b.doneByDay[w0 + it]?.size ?: 0 })
        (0..6).forEach { i ->
            val d = w0 + i; val n = b.doneByDay[d]?.size ?: 0
            val x = 200f + i * 112f; val h = 330f * n / max
            c.drawRoundRect(RectF(x, 1020f - h, x + 80f, 1020f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (d in b.honest) green else 0xFF9AA98F.toInt() })
            c.text(dayShort(i), x + 40f, 1070f, 36f, mute, bold, Paint.Align.CENTER)
            if (n > 0) c.text("$n", x + 40f, 1010f - h, 36f, ink, bold, Paint.Align.CENTER)
        }
        b.posts.first { it.kind.id == "secretary" }.let { m -> c.pic("pet_secretary_${frameOf(m.stage, cheer = true)}", 900f, 1240f, 190f) }
        stamp(c, tr("ИСПОЛНЕНО", "DONE"), 380f, 1220f)
    }

    /** The quarter: the office's report with the staff and the stamps. */
    private fun quarter(c: Canvas) {
        val t = LocalDate.ofEpochDay(b.today)
        val q = t.get(IsoFields.QUARTER_OF_YEAR)
        val from = LocalDate.of(t.year, (q - 1) * 3 + 1, 1).toEpochDay()
        val l = b.doneIn(from, b.today)
        frame(c, tr("Квартальный отчёт", "Quarterly report"), tr("$q-й квартал ${t.year} · ${Level.title(b.level).lowercase()}", "Q$q ${t.year} · ${Level.title(b.level).lowercase()}"))
        row(c, 330f, tr("Сделано дел", "Tasks done"), fmt(l.size))
        row(c, 388f, tr("Часов работы", "Hours of work"), fmt1(l.sumOf { b.est(it) } / 60.0))
        row(c, 446f, tr("Трудных – первыми", "Hardest first"), fmt(l.count { b.frogEaten(it) }))
        row(c, 504f, tr("Честных дней", "Honest days"), fmt(b.honest.count { it >= from }))
        row(c, 562f, tr("Проектов сдано", "Projects delivered"), fmt(b.folders.count { it.closed >= from }))
        val top = l.groupBy { it.folderId }.filterKeys { it > 0 }.maxByOrNull { it.value.size }
        top?.let { (fid, tl) -> b.folderById[fid]?.let { f -> row(c, 620f, tr("Главный проект", "Top project"), f.title.take(18)); c.text(count(tl.size, "дело", "дела", "дел", "task", "tasks"), W - 120f, 668f, 32f, mute, bold, Paint.Align.RIGHT) } }
        // the staff in a row
        val staff = b.staff.filter { it.hatched }.sortedByDescending { it.xp }.take(5)
        staff.forEachIndexed { i, m ->
            val x = W / 2f + (i - (staff.size - 1) / 2f) * 175f
            c.pic("pet_${m.kind.id}_${frameOf(m.stage)}", x, 1010f, 170f * stageScale(m.stage).coerceAtLeast(.8f))
            c.text(m.name.take(10), x, 1052f, 30f, ink, bold, Paint.Align.CENTER)
            c.text(Grow.name(m.stage).take(16), x, 1088f, 24f, mute, bold, Paint.Align.CENTER)
        }
        b.stamps.groupBy { it.ladder.id }.values.map { it.last() }.take(6).forEachIndexed { i, s -> c.pic("stamp_${s.ladder.pic}", 200f + i * 136f, 1260f, 110f) }
        stamp(c, tr("УТВЕРЖДАЮ", "APPROVED"), 820f, 300f, green)
    }

    /** The office itself, as it stands, with the staff. */
    private fun office(c: Canvas) {
        frame(c, Level.title(b.level), tr("уровень ${b.level} · штат ${b.staff.count { it.hatched }}", "level ${b.level} · staff ${b.staff.count { it.hatched }}"))
        val room = bmp("room_bg") ?: return
        val rh = 1000f; val rw = rh * room.width / room.height
        val r = RectF(W / 2f - rw / 2, 270f, W / 2f + rw / 2, 270f + rh)
        c.drawRect(RectF(r.left + rw * Room.WL, r.top + rh * Room.WT, r.left + rw * Room.WR, r.top + rh * Room.WB), Paint().apply { color = 0xFF9CC8E6.toInt() })
        c.drawBitmap(room, null, r, Paint().apply { isFilterBitmap = true })
        Decors.all.filter { it.id in b.s.items }.sortedBy { if (it.back) 0 else 1 }.forEach { d ->
            val bm = bmp("decor_${d.id}") ?: return@forEach
            val dw = rw * d.w; val dh = dw * bm.height / bm.width
            c.drawBitmap(bm, null, RectF(r.left + rw * d.x - dw / 2, r.top + rh * d.y - dh, r.left + rw * d.x + dw / 2, r.top + rh * d.y), Paint().apply { isFilterBitmap = true })
        }
        b.onStage.take(Room.spots.size).forEachIndexed { i, m ->
            val sp = Room.spots[i]
            val size = rw * sp.size * stageScale(m.stage)
            val name = if (m.stage < 0) eggOf(m.kind.id) else "pet_${m.kind.id}_${frameOf(m.stage, b.mood(m).let { if (it == app.deskling.domain.Mood.ASLEEP) app.deskling.domain.Mood.CALM else it })}"
            c.pic(name, r.left + rw * sp.x, r.top + rh * sp.y, size * .92f)
        }
        c.drawRect(r, Paint().apply { style = Paint.Style.STROKE; strokeWidth = 6f; color = 0xFF6B4426.toInt() })
    }
}

/** Saves the card and opens the system share sheet. */
fun share(ctx: Context, bm: Bitmap) {
    val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
    val f = File(dir, "deskling.png"); f.outputStream().use { bm.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), tr("Поделиться отчётом", "Share the report")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** The card shelf: swipe between cards, post or story, share. */
@Composable
fun ShareSheet(b: Book, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val cards = remember(b) { cardsFor(b) }
    val pager = rememberPagerState(0) { cards.size }
    var fmt by remember { mutableIntStateOf(0) }
    Sheet(onDone) {
        Text(tr("Отчёт конторы", "The office report"), style = T.h2)
        Text(tr("Листай – выбери, чем поделиться.", "Swipe to pick what to share."), style = T.small)
        Segments(listOf(tr("Пост 4:5", "Post 4:5"), tr("Сторис 9:16", "Story 9:16")), fmt, Modifier.padding(top = 8.dp)) { fmt = it }
        HorizontalPager(pager, Modifier.fillMaxWidth().padding(top = 10.dp), pageSpacing = 12.dp, contentPadding = PaddingValues(horizontal = if (fmt == 1) 70.dp else 36.dp)) { i ->
            val img by produceState<Bitmap?>(null, cards[i], fmt) { value = withContext(Dispatchers.Default) { runCatching { Painter(ctx, b).render(cards[i], fmt == 1) }.getOrNull() } }
            Box(Modifier.fillMaxWidth().aspectRatio(if (fmt == 1) 1080f / 1920f else 1080f / 1350f).clip(RoundedCornerShape(8.dp)).background(C.card2), contentAlignment = Alignment.Center) {
                img?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth()) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
            cards.indices.forEach { i -> Box(Modifier.padding(3.dp).size(if (i == pager.currentPage) 9.dp else 6.dp).clip(CircleShape).background(if (i == pager.currentPage) C.acc else C.line)) }
        }
        Btn(tr("Поделиться", "Share"), Modifier.fillMaxWidth().padding(top = 10.dp)) { share(ctx, Painter(ctx, b).render(cards[pager.currentPage], fmt == 1)) }
        Spacer(Modifier.height(8.dp))
    }
}
