package app.deskling.widget

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Lang
import app.deskling.domain.tr
import app.deskling.ui.art.Mini
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Mic
import app.deskling.ui.theme.C
import app.deskling.ui.theme.DeskTheme
import app.deskling.ui.theme.T
import kotlinx.coroutines.launch

/**
 * The line a widget opens over the home screen, without the whole office: a note goes to the inbox word for word,
 * a task is understood like in the app («завтра в 10 #ремонт»). The microphone writes too.
 */
class QuickNote : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.ru = resources.configuration.locales[0].language == "ru"
        val note = intent.getBooleanExtra(NOTE, true)
        val t = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(t, t), navigationBarStyle = SystemBarStyle.auto(t, t))
        lifecycleScope.launch {
            val theme = container.settings.now().theme
            setContent {
                val sys = isSystemInDarkTheme()
                DeskTheme(when (theme) { "dark" -> true; "light" -> false; else -> sys }) { Line(note) }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Line(note: Boolean) {
        var text by remember { mutableStateOf("") }
        val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said -> text = (text.trim() + " " + said).trim() }
        }
        // the dimmed home screen: a tap past the slip closes it
        Box(Modifier.fillMaxSize().background(Color(0x66000000)).tap { finish() }, contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(10.dp).clip(RoundedCornerShape(20.dp)).background(C.bg).tap { }.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Mini("secretary", 34.dp)
                    Text(if (note) tr("Заметка", "Quick note") else tr("Новое дело", "New task"), style = T.h2, modifier = Modifier.padding(start = 8.dp))
                }
                Box(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(8.dp)).background(C.card)) {
                    Field(text, { text = it }, if (note) tr("Что запомнить?", "What to remember?") else tr("Позвонить заказчику завтра в 15:00", "Call the client tomorrow at 3pm"),
                        Modifier.fillMaxWidth().padding(end = 48.dp), single = false, autoFocus = true)
                    Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(40.dp).clip(CircleShape).background(C.accSoft).tap {
                        runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.ru) "ru-RU" else "en-US").putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Говори – я записываю", "Speak – I'm writing"))) }
                            .onFailure { toast(tr("На телефоне нет распознавания речи", "No speech recognition on this phone")) }
                    }, contentAlignment = Alignment.Center) { Mic(C.acc) }
                }
                Text(if (note) tr("Заметка ляжет во «Входящие» – разберёшь потом.", "The note goes to the inbox – sort it out later.")
                    else tr("Дату, время и #папку я пойму сама.", "I'll understand the date, time and #folder."), style = T.small, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ghost(tr("Отмена", "Cancel"), Modifier.weight(1f)) { finish() }
                    Btn(tr("Записать", "Write down"), Modifier.weight(1f), enabled = text.isNotBlank()) { save(text, note) }
                }
            }
        }
    }

    /** Saved on the app's own scope, so closing the slip at once loses nothing. */
    private fun save(text: String, note: Boolean) {
        val c = container
        c.write {
            val said = if (note) {
                // the first line is the title, the rest stays in the note
                val lines = text.trim().lines()
                val t = saveTask(Task(title = lines.first().trim().take(200), note = lines.drop(1).joinToString("\n").trim(), created = nowMs(), inbox = true))
                tr("Во входящие: ${t.title}", "To the inbox: ${t.title}")
            } else capture(text)?.let { t -> if (t.inbox) tr("Во входящие: ${t.title}", "To the inbox: ${t.title}") else tr("Записано: ${t.title}", "Written down: ${t.title}") }
            said?.let { toast(it) }
        }
        finish()
    }

    private fun toast(s: String) = Toast.makeText(applicationContext, s, Toast.LENGTH_SHORT).show()

    companion object { const val NOTE = "note" }
}
