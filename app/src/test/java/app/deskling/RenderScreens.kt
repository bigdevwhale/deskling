package app.deskling

import android.graphics.Bitmap
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import app.deskling.data.DemoSeed
import app.deskling.domain.Book
import app.deskling.domain.Lang
import app.deskling.ui.Onboarding
import app.deskling.ui.Root
import app.deskling.ui.Start
import app.deskling.ui.theme.DeskTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Every screen of the demo drawn to PNGs in app/build/art/screens (run with `-Prender`), at a phone's size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ru-w393dp-h873dp-xxhdpi")
class RenderScreens {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = File(System.getProperty("render.out") ?: "build/art", "screens").apply { mkdirs() }

    private fun shot(name: String) {
        repeat(6) { rule.mainClock.advanceTimeBy(400); Thread.sleep(150); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(b)) }
        File(out, "${if (System.getProperty("render.lang") == "en") "en-" else ""}$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun render() {
        val en = System.getProperty("render.lang") == "en"
        if (en) org.robolectric.RuntimeEnvironment.setQualifiers("+en")
        Lang.ru = !en
        val c = ApplicationProvider.getApplicationContext<DeskApp>().container
        var minute = 11 * 60
        c.minute = { minute }
        c.nowMs = { java.time.LocalDate.ofEpochDay(c.clock()).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + minute * 60_000L }
        var i by mutableIntStateOf(-1)
        var dark by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { DeskTheme(dark) { key(i) { if (i == -2) Onboarding() else { val s by c.settings.settings.collectAsState(null); s?.let { st -> if (i >= 0 && st.onboarded) Root(st) } } } } }
        rule.runOnUiThread { i = -2 }; shot("0-onboarding")
        pump { DemoSeed.seedIfEmpty(c) }
        val tasks = pump { c.dao.taskList() }
        val folders = pump { c.dao.folderList() }
        val frog = tasks.first { it.frog == c.clock() }
        val trip = tasks.first { it.trip && it.open }
        val line = if (en) "Call Peters on Friday at 3pm #Northern ~30m" else "Позвонить Петрову в пятницу в 15:00 #Северный ~30м"
        val shots = listOf(
            "1-today" to (0 to null), "2-tasks" to (1 to null), "3-trays" to (1 to "tool:0"), "3b-board" to (1 to "tool:1"), "3c-month" to (1 to "tool:2"), "3d-timesheet" to (1 to "tool:3"),
            "4-office" to (3 to null), "4b-staff" to (3 to "staff"), "4t-time" to (2 to null), "4u-timepick" to (2 to "timepick"), "5-task" to (0 to "task:${frog.id}"), "5b-trip" to (0 to "task:${trip.id}"), "6-capture" to (0 to "capture:$line"),
            "7-brief" to (3 to "brief"), "8-review" to (3 to "review"), "9-folder" to (1 to "folder:${folders[0].id}"), "10-member" to (3 to "member:post:secretary"),
            "11-shop" to (3 to "shop"), "12-settings" to (0 to "settings"), "13-routine" to (0 to "routine"), "14-share" to (3 to "share"),
            "17-when" to (0 to "task:${frog.id}:when"),
        )
        for ((n, sh) in shots.withIndex()) {
            Start.tab = sh.second.first; Start.open = sh.second.second
            rule.runOnUiThread { i = n }
            shot(sh.first)
        }
        minute = 22 * 60; Start.tab = 3; Start.open = null; rule.runOnUiThread { i = 100 }; shot("4c-office-night")
        minute = 11 * 60
        pump { c.settings.update { it.copy(items = app.deskling.domain.Decors.all.map { d -> d.id }.toSet()) } }
        rule.runOnUiThread { i = 102 }; shot("4d-office-full")
        rule.runOnUiThread { dark = true; i = 103 }; shot("16-dark")
        Start.tab = 1; Start.open = null; rule.runOnUiThread { i = 104 }; shot("16b-dark-tasks")
        rule.runOnUiThread { dark = false; i = 105 }
        val b = pump { Book(c.dao.taskList(), c.dao.folderList(), c.settings.now(), c.clock(), 11 * 60) }
        val cards = File(out.parentFile, "cards").apply { mkdirs() }
        app.deskling.ui.share.cardsFor(b).forEachIndexed { k, card ->
            listOf(false, true).forEach { story ->
                val bmp = app.deskling.ui.share.Painter(rule.activity, b).render(card, story)
                File(cards, "$k-$card${if (story) "-story" else ""}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
        }
    }

    /** What came with 1.8.0 (#46–#53): run alone with `--tests '*RenderScreens.december'`. */
    @Test fun december() {
        val en = System.getProperty("render.lang") == "en"
        if (en) org.robolectric.RuntimeEnvironment.setQualifiers("+en")
        Lang.ru = !en
        val c = ApplicationProvider.getApplicationContext<DeskApp>().container
        c.minute = { 11 * 60 }
        c.nowMs = { c.at(c.clock(), 11 * 60) }
        val d = c.clock()
        fun s(ru: String, e: String) = if (en) e else ru
        val (late, steps, lesson) = pump {
            DemoSeed.seedIfEmpty(c)
            fun task(title: String) = app.deskling.data.Task(title = title, created = c.nowMs(), inbox = false)
            val late = c.saveTask(task(s("Согласовать документы", "Get the papers agreed")).copy(day = d + 6, deadline = d + 1, urgent = true, important = true))
            val steps = c.saveTask(task(s("Экспертиза склада", "Warehouse survey")).copy(day = d + 1, deadline = d + 4, waitFor = s("Петров, бухгалтерия", "Peters, accounts"), nudge = c.at(d + 3, 9 * 60)).withItems(
                listOf(s("Выехать на место", "Go to the site") to true, s("Позвонить кадастровому инженеру", "Call the surveyor") to false, s("Подписать", "Sign it") to false, s("Отправить", "Send it") to false),
                mapOf(s("Позвонить кадастровому инженеру", "Call the surveyor") to d, s("Подписать", "Sign it") to d + 2, s("Отправить", "Send it") to d + 5)))
            c.setFrog(steps, s("Позвонить кадастровому инженеру", "Call the surveyor"))
            val lesson = c.saveTask(task(s("Урок английского", "English lesson")).copy(day = d, time = 17 * 60, repeat = "w", skips = "${d + 14}"))
            Triple(late, steps, lesson)
        }
        var i by mutableIntStateOf(-1)
        var dark by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { DeskTheme(dark) { key(i) { val st by c.settings.settings.collectAsState(null); st?.let { if (i >= 0 && it.onboarded) Root(it) } } } }
        listOf("d1-late" to (0 to "task:${late.id}"), "d2-late-when" to (0 to "task:${late.id}:when"), "d3-steps" to (0 to "task:${steps.id}:items"), "d4-wait" to (0 to "task:${steps.id}:wait"),
            "d5-steps-card" to (0 to "task:${steps.id}"), "d6-lesson" to (0 to "task:${lesson.id}"), "d7-today" to (0 to null), "d8-brief" to (3 to "brief"), "d9-period" to (2 to null)).forEachIndexed { n, (name, at) ->
            app.deskling.ui.Start.tab = at.first; Start.open = at.second
            rule.runOnUiThread { i = n }; shot(name)
            fun tap(ru: String, e: String) { rule.onAllNodes(androidx.compose.ui.test.hasText(s(ru, e), substring = true))[0].performScrollToIf().performClick(); rule.mainClock.advanceTimeBy(600) }
            if (name == "d8-brief") { tap("Пропустить входящие", "Skip the inbox"); shot("d8b-plan"); tap("Дальше: трудное дело", "Next: the hard one"); shot("d8c-hard") }
            if (name == "d9-period") { tap("Период", "Period"); shot("d9b-month"); rule.onNode(androidx.compose.ui.test.hasText(s("год", "yr"))).performClick(); shot("d9c-year") }
        }
        rule.runOnUiThread { dark = true; i = 50 }; Start.tab = 0; Start.open = "task:${steps.id}:items"; shot("d10-dark")
    }
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToIf() = also { runCatching { it.performScrollTo() } }
}
