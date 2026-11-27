package app.deskling.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.deskling.domain.count
import androidx.glance.ColorFilter
import androidx.glance.layout.ContentScale
import androidx.glance.text.FontFamily
import androidx.glance.text.TextAlign
import app.deskling.domain.fmtDay
import app.deskling.domain.weekday
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.deskling.MainActivity
import app.deskling.R
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Lang
import app.deskling.domain.hm
import app.deskling.domain.tr
import app.deskling.ui.theme.Dark
import app.deskling.ui.theme.Light
import app.deskling.ui.theme.Pal
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The widgets follow every change on the desk: a burst of saves redraws them once. */
object Widgets {
    private var pending: Job? = null

    fun refresh(ctx: Context) {
        val c = ctx.container
        pending?.cancel()
        pending = c.scope.launch {
            delay(300)
            runCatching { TodayWidget().updateAll(c.app); NoteWidget().updateAll(c.app) }
        }
    }

    /** The app's paper colours; the app's own light/dark choice wins over the phone's. */
    suspend fun palette(ctx: Context): Pal = when (ctx.container.settings.now().theme) {
        "dark" -> Dark
        "light" -> Light
        else -> if ((ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES) Dark else Light
    }

    fun lang(ctx: Context) { Lang.ru = ctx.resources.configuration.locales[0].language == "ru" }

    fun open(ctx: Context, task: Long = 0): Intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .apply { if (task > 0) putExtra("task", task) }

    fun write(ctx: Context, note: Boolean): Intent = Intent(ctx, QuickNote::class.java).putExtra(QuickNote.NOTE, note)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
}

private fun cp(c: Color) = ColorProvider(c)
private fun tint(c: Color) = ColorFilter.tint(cp(c))
/** A rounded patch of colour: a tinted white shape, so the corners are round on every Android. */
private fun GlanceModifier.paper(shape: Int, c: Color) = background(ImageProvider(shape), ContentScale.FillBounds, tint(c))

/** The round button with a plus: «write it down». */
@Composable
private fun PlusButton(p: Pal, size: Int, onClick: androidx.glance.action.Action) {
    Box(GlanceModifier.size(size.dp).paper(R.drawable.wg_circle, p.acc).clickable(onClick), contentAlignment = Alignment.Center) {
        Image(ImageProvider(R.drawable.wg_plus), contentDescription = tr("Записать", "Write down"), modifier = GlanceModifier.size((size * 0.55f).dp), colorFilter = tint(p.accInk))
    }
}

// ---------------- today's tasks ----------------

/** Today's list as on the desk: tick a task off right here, tap it to open it, «+» to write a new one. */
class TodayWidget : GlanceAppWidget() {
    // the list is cut to what fits, so the widget needs its real size
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Widgets.lang(context)
        val c = context.container
        val first = c.book()
        val p = Widgets.palette(context)
        provideContent {
            // the widget watches the tables: a tick (here or in the app) redraws it at once
            val tasks by c.dao.tasks().collectAsState(first.tasks)
            val folders by c.dao.folders().collectAsState(first.folders)
            val b = remember(tasks, folders) { Book(tasks, folders, first.s, c.clock(), c.minute(), nowMs = c.nowMs()) }
            Today(context, b, p)
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

/**
 * The widget as a little desk: the Secretary over the date (at work, cheering when all is done, dozing when there's nothing),
 * the day's tasks as dots, a strip of the desk's wood, then the tasks as slips with their folder's tab colour.
 */
@Composable
private fun Today(ctx: Context, b: Book, p: Pal) {
    val list = b.todayList.take(40)
    val done = b.doneToday.size
    val all = done + list.size
    val open = actionStartActivity(Widgets.open(ctx))
    // no scrolling (nothing on a widget shows it scrolls): as many slips as fit; «ещё N →» by the dots opens the rest in the app
    val fit = (((LocalSize.current.height.value - HEAD) / SLIP).toInt()).coerceIn(1, 9)
    val shown = list.take(fit)
    val more = list.size - shown.size
    Column(GlanceModifier.fillMaxSize().appWidgetBackground().paper(R.drawable.wg_round20, p.bg)) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val frame = when { list.isEmpty() && done > 0 -> 4; list.isEmpty() -> 5; else -> 3 }
            Image(ImageProvider(petRes(ctx, "secretary", frame)), contentDescription = null, modifier = GlanceModifier.size(44.dp).clickable(open))
            Column(GlanceModifier.defaultWeight().padding(start = 8.dp).clickable(open)) {
                Text(tr("Сегодня", "Today"), style = TextStyle(color = cp(p.ink), fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif), maxLines = 1)
                Text(weekday(b.today) + ", " + fmtDay(b.today), style = TextStyle(color = cp(p.mute), fontSize = 12.sp), maxLines = 1)
            }
            PlusButton(p, 38, actionStartActivity(Widgets.write(ctx, note = false)))
        }
        // the day's progress, as in the app: a dot per task, the done ones stamped; the way to the rest on the right
        if (all > 0) Row(GlanceModifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            val dots = minOf(all, 10)
            val filled = if (all <= 10) done else (done * 10 + all / 2) / all
            // as two runs of letters: a widget's row holds no more than ten things
            val dot = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (filled > 0) Text("● ".repeat(filled), style = dot.copy(color = cp(p.stamp)), maxLines = 1)
            if (dots > filled) Text("○ ".repeat(dots - filled), style = dot.copy(color = cp(p.mute)), maxLines = 1)
            Text(" $done/$all", style = TextStyle(color = cp(if (list.isEmpty()) p.ok else p.mute), fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1,
                modifier = GlanceModifier.defaultWeight())
            if (more > 0) Text(tr("ещё ", "") + count(more, "дело", "дела", "дел", "more task", "more tasks") + " →", maxLines = 1,
                style = TextStyle(color = cp(p.acc), fontSize = 13.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.clickable(open).padding(vertical = 4.dp))
        }
        // the edge of the desk
        Box(GlanceModifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)) { Box(GlanceModifier.fillMaxWidth().height(3.dp).paper(R.drawable.wg_round3, p.wood)) {} }
        if (list.isEmpty()) {
            Column(GlanceModifier.fillMaxSize().padding(12.dp).clickable(open), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (done > 0) tr("Всё сделано – можно и чаю", "All done – time for tea") else tr("На сегодня дел нет", "Nothing for today"),
                    style = TextStyle(color = cp(if (done > 0) p.ok else p.ink), fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center))
                if (b.inbox.isNotEmpty()) Text(tr("Во входящих ждут: ${b.inbox.size}", "Waiting in the inbox: ${b.inbox.size}"),
                    style = TextStyle(color = cp(p.mute), fontSize = 12.sp, textAlign = TextAlign.Center), modifier = GlanceModifier.padding(top = 2.dp))
            }
        } else Column(GlanceModifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, bottom = 6.dp)) {
            shown.forEach { t -> Slip(ctx, b, p, t) }
        }
    }
}

private val TaskKey = ActionParameters.Key<Long>("task")
/** The height a slip takes on the widget, dp (one line of title, the folder under it, the gap), and the header's above the slips. */
private const val SLIP = 46f
private const val HEAD = 84f

/** A task as a slip of paper: the folder's tab colour on the left, the circle to tick, the title, the folder and the hour under it. */
@Composable
private fun Slip(ctx: Context, b: Book, p: Pal, t: Task) {
    val late = b.overdue(t)
    val f = b.folderById[t.folderId]
    val tab = f?.let { Color(0xFF000000 or it.color) }
    Box(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(GlanceModifier.fillMaxWidth().paper(R.drawable.wg_round12, p.card).padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            // the folder's tab colour, a little in from the slip's round corner
            Box(GlanceModifier.padding(start = 6.dp)) { Box(GlanceModifier.width(4.dp).height(26.dp).paper(R.drawable.wg_round3, tab ?: p.card)) {} }
            // the circle to tick: red for the burning and the late ones
            Box(GlanceModifier.size(38.dp).clickable(actionRunCallback<DoneAction>(actionParametersOf(TaskKey to t.id))), contentAlignment = Alignment.Center) {
                Image(ImageProvider(R.drawable.wg_ring), contentDescription = tr("Сделано", "Done"), modifier = GlanceModifier.size(22.dp),
                    colorFilter = tint(if (b.hot(t) || late) p.stamp else p.mute))
            }
            Column(GlanceModifier.defaultWeight().padding(vertical = 5.dp).clickable(actionStartActivity(Widgets.open(ctx, t.id)))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (t.frog == b.today) {
                        Image(ImageProvider(R.drawable.ic_frog), contentDescription = null, modifier = GlanceModifier.size(16.dp))
                        Spacer(GlanceModifier.width(4.dp))
                    }
                    Text(t.title, maxLines = 1, style = TextStyle(color = cp(p.ink), fontSize = 14.sp, fontWeight = if (t.important) FontWeight.Bold else FontWeight.Normal))
                }
                if (f != null || late) Row {
                    if (f != null) Text(f.title, maxLines = 1, style = TextStyle(color = cp(tab ?: p.mute), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    if (late) Text((if (f != null) " · " else "") + tr("просрочено", "overdue"), maxLines = 1, style = TextStyle(color = cp(p.bad), fontSize = 11.sp))
                }
            }
            if (t.time >= 0) Text(hm(t.time), modifier = GlanceModifier.padding(start = 6.dp),
                style = TextStyle(color = cp(if (late) p.bad else p.mute), fontSize = 13.sp, fontWeight = FontWeight.Bold))
        }
    }
}

/** A pet's picture by kind and frame (res/drawable-nodpi), the Secretary if there is none. */
@android.annotation.SuppressLint("DiscouragedApi")
private fun petRes(ctx: Context, kind: String, frame: Int): Int =
    ctx.resources.getIdentifier("pet_${kind}_$frame", "drawable", ctx.packageName).takeIf { it != 0 } ?: R.drawable.pet_secretary_2

/** A tick on the widget: the task is done, exactly as in the app (a repeating one puts its next copy on the desk). */
class DoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskKey] ?: return
        val c = context.container
        val t = c.dao.task(id)?.takeIf { it.open } ?: return
        c.complete(t)
        TodayWidget().updateAll(context)
    }
}

// ---------------- the quick note ----------------

/** A slip of paper to jot on: one tap opens the line, the note goes to the inbox. */
class NoteWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Widgets.lang(context)
        val p = Widgets.palette(context)
        val inbox = context.container.book().inbox.size
        provideContent { Note(context, p, inbox) }
    }
}

class NoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoteWidget()
}

/** The slip to jot on: an open envelope, the word, the inbox count; the whole slip is the button. */
@Composable
private fun Note(ctx: Context, p: Pal, inbox: Int) {
    val write = actionStartActivity(Widgets.write(ctx, note = true))
    Row(GlanceModifier.fillMaxSize().appWidgetBackground().paper(R.drawable.wg_round20, p.bg).clickable(write).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(R.drawable.prop_letter), contentDescription = null, modifier = GlanceModifier.size(42.dp))
        Column(GlanceModifier.defaultWeight().padding(start = 8.dp)) {
            Text(tr("Заметка", "Quick note"), style = TextStyle(color = cp(p.ink), fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif), maxLines = 1)
            Text(if (inbox > 0) tr("во входящих: $inbox", "in the inbox: $inbox") else tr("записать мысль", "jot a thought down"),
                style = TextStyle(color = cp(p.mute), fontSize = 12.sp), maxLines = 1)
        }
    }
}
