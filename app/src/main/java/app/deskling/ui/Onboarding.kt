package app.deskling.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deskling.container
import app.deskling.data.Routine
import app.deskling.domain.Say
import app.deskling.domain.dayShort
import app.deskling.domain.hm
import app.deskling.domain.tr
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Office
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.Segments
import app.deskling.ui.components.tap
import app.deskling.ui.tasks.Pill
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/**
 * The first visit: the office in the oak, the Secretary introduces herself and gets a name; the working day is set
 * (sleep, office hours, workdays); the first task is written down.
 */
@Composable
fun Onboarding() {
    val c = LocalContext.current.container
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var fem by remember { mutableStateOf(false) }
    var r by remember { mutableStateOf(Routine()) }
    var first by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(22.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(if (it <= step) C.acc else C.track)) }
        }
        when (step) {
            0 -> {
                Text(tr("Контора", "Deskling"), style = T.title)
                Text(tr("Зверьки-секретари для рабочих дел", "Little office creatures for your work"), style = T.small)
                Box(Modifier.fillMaxWidth().height(260.dp).padding(top = 12.dp).clip(RoundedCornerShape(12.dp))) {
                    Office(app.deskling.domain.Book(emptyList(), emptyList(), app.deskling.data.Settings(), c.clock(), 12 * 60), Modifier.fillMaxSize())
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
                    Creature("secretary", 1, 110.dp)
                    Text(tr("Здравствуйте! Я ваш секретарь. Говорите, что нужно сделать, – я запишу, разложу по папкам, напомню и не дам взять больше, чем влезет в день.",
                        "Hello! I'm your secretary. Tell me what needs doing – I'll write it down, file it, remind you, and won't let you take on more than fits in a day."),
                        style = T.handS, modifier = Modifier.weight(1f).padding(start = 6.dp, bottom = 8.dp))
                }
                Field(name, { name = it }, tr("Как меня зовут? Например, Тесёмка", "What's my name? Say, Tassel"), Modifier.fillMaxWidth().padding(top = 10.dp))
                Text(tr("Как к вам обращаться?", "How should we address you?"), style = T.sec, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                Segments(listOf(tr("Сделал", "He"), tr("Сделала", "She")), if (fem) 1 else 0) { fem = it == 1; Say.fem = fem }
                Spacer(Modifier.height(18.dp))
                Btn(tr("Дальше", "Next"), Modifier.fillMaxWidth()) { step = 1 }
            }
            1 -> {
                Row(verticalAlignment = Alignment.Bottom) {
                    Creature("clockmaker", 3, 96.dp)
                    Text(tr("Это Часовщик. Он считает, сколько у вас на самом деле свободных часов. Расскажите ему про свой день.",
                        "This is the Clockmaker. He counts how many free hours you really have. Tell him about your day."), style = T.handS, modifier = Modifier.weight(1f).padding(start = 6.dp, bottom = 8.dp))
                }
                Stepper(tr("Подъём", "Wake up"), hm(r.wake), { r = r.copy(wake = (r.wake - 30 + 1440) % 1440) }) { r = r.copy(wake = (r.wake + 30) % 1440) }
                Stepper(tr("Отбой", "Bedtime"), hm(r.sleep), { r = r.copy(sleep = (r.sleep - 30 + 1440) % 1440) }) { r = r.copy(sleep = (r.sleep + 30) % 1440) }
                Stepper(tr("Начало работы", "Work starts"), hm(r.open), { r = r.copy(open = (r.open - 30).coerceAtLeast(5 * 60)) }) { r = r.copy(open = (r.open + 30).coerceAtMost(r.close - 60)) }
                Stepper(tr("Конец работы", "Work ends"), hm(r.close), { r = r.copy(close = (r.close - 30).coerceAtLeast(r.open + 60)) }) { r = r.copy(close = (r.close + 30).coerceAtMost(23 * 60 + 30)) }
                Stepper(tr("Дорога в день", "Commute a day"), app.deskling.domain.minsShort(r.road), { r = r.copy(road = (r.road - 15).coerceAtLeast(0)) }) { r = r.copy(road = r.road + 15) }
                Text(tr("РАБОЧИЕ ДНИ", "WORKDAYS"), style = T.sec, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (1..7).forEach { d -> Pill(dayShort(d - 1), d in r.workdays) { r = r.copy(workdays = if (d in r.workdays) r.workdays - d else r.workdays + d) } }
                }
                Text(tr("Еду, отдых и домашние дела можно уточнить потом в настройках Табеля.", "Meals, rest and housework can be fine-tuned later in the timesheet settings."), style = T.tiny, modifier = Modifier.padding(top = 10.dp))
                Spacer(Modifier.height(18.dp))
                Btn(tr("Дальше", "Next"), Modifier.fillMaxWidth()) { step = 2 }
            }
            else -> {
                Row(verticalAlignment = Alignment.Bottom) {
                    Creature("secretary", 3, 100.dp)
                    Text(tr("Что записать первым? Пишите как говорите: «позвонить заказчику в пятницу в 15:00», «отчёт к 15-му», «заключение – в марте».",
                        "What shall I write down first? Write the way you'd say it: «call the client on Friday at 3pm», «report by the 15th», «the appraisal – in March»."),
                        style = T.handS, modifier = Modifier.weight(1f).padding(start = 6.dp, bottom = 8.dp))
                }
                Field(first, { first = it }, tr("Позвонить заказчику в пятницу в 15:00", "Call the client on Friday at 3pm"), Modifier.fillMaxWidth().padding(top = 10.dp), single = false)
                if (first.isNotBlank()) {
                    val d = app.deskling.domain.Parse.read(first, c.clock(), c.minute())
                    Text("→ " + d.title + (if (d.day > 0) " · " + app.deskling.ui.tasks.dayTitle(app.deskling.domain.Book(emptyList(), emptyList(), app.deskling.data.Settings(), c.clock()), d.day).lowercase() else "") +
                        (if (d.time >= 0) " · " + hm(d.time) else ""), style = T.mono.copy(color = C.blue), modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(18.dp))
                fun finish(line: String) {
                    val n = name.trim()
                    c.write {
                        settings.update { it.copy(fem = fem, routine = r.copy(set = true), names = if (n.isNotEmpty()) it.names + ("secretary" to n) else it.names, ranks = it.ranks + ("post:secretary" to 0)) }
                        if (line.isNotBlank()) capture(line)
                        settings.update { it.copy(onboarded = true) }
                    }
                }
                Btn(tr("Записать и открыть контору", "Write it and open the office"), Modifier.fillMaxWidth(), enabled = first.isNotBlank()) { finish(first) }
                Ghost(tr("Пока без дел", "No tasks yet"), Modifier.fillMaxWidth().padding(top = 8.dp)) { finish("") }
            }
        }
        if (step > 0) Text(tr("Назад", "Back"), style = T.smallB.copy(color = C.mute), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).tap { step-- })
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, modifier = Modifier.weight(1f))
        Box(Modifier.size(36.dp).clip(CircleShape).background(C.card2).tap(onMinus), contentAlignment = Alignment.Center) { Icon(Icons.MINUS, C.ink, 16.dp) }
        Text(value, style = T.bodyB, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp).size(70.dp, 22.dp))
        Box(Modifier.size(36.dp).clip(CircleShape).background(C.card2).tap(onPlus), contentAlignment = Alignment.Center) { Icon(Icons.PLUS, C.ink, 16.dp) }
    }
}
