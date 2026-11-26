package app.deskling

import android.graphics.Bitmap
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import app.deskling.data.DemoSeed
import app.deskling.domain.Book
import app.deskling.domain.Lang
import app.deskling.ui.Onboarding
import app.deskling.ui.Root
import app.deskling.ui.Start
import app.deskling.ui.theme.DeskTheme
import kotlinx.coroutines.runBlocking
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
        runBlocking { DemoSeed.seedIfEmpty(c) }
        val tasks = runBlocking { c.dao.taskList() }
        val folders = runBlocking { c.dao.folderList() }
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
        runBlocking { c.settings.update { it.copy(items = app.deskling.domain.Decors.all.map { d -> d.id }.toSet()) } }
        rule.runOnUiThread { i = 102 }; shot("4d-office-full")
        rule.runOnUiThread { dark = true; i = 103 }; shot("16-dark")
        Start.tab = 1; Start.open = null; rule.runOnUiThread { i = 104 }; shot("16b-dark-tasks")
        rule.runOnUiThread { dark = false; i = 105 }
        val b = runBlocking { Book(c.dao.taskList(), c.dao.folderList(), c.settings.now(), c.clock(), 11 * 60) }
        val cards = File(out.parentFile, "cards").apply { mkdirs() }
        app.deskling.ui.share.cardsFor(b).forEachIndexed { k, card ->
            listOf(false, true).forEach { story ->
                val bmp = app.deskling.ui.share.Painter(rule.activity, b).render(card, story)
                File(cards, "$k-$card${if (story) "-story" else ""}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
        }
    }
}
