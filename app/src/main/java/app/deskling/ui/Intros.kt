package app.deskling.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.deskling.container
import app.deskling.domain.Say
import app.deskling.domain.tr
import app.deskling.ui.art.Creature
import app.deskling.ui.components.Btn
import app.deskling.ui.components.tap
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/** A first-visit introduction to one screen: who explains it, the title and a few short points. */
class Intro(val id: String, val kind: String, val title: String, val points: List<String>)

/** The introduction for what is on top now: the page over the tabs, or the tab itself. */
fun introFor(top: Screen?, tab: Int): Intro? = when (top) {
    null -> when (tab) {
        0 -> Intro("i.today", "secretary", tr("Сегодня", "Today"), listOf(
            tr("Здесь только дела на сегодня. Кружок справа – отметить «исполнено».", "Only today's tasks live here. The circle on the right marks one done."),
            tr("Внизу – «Записать дело». Пишите как говорите: «позвонить заказчику в пятницу в 15:00» – дата и время поймутся сами.",
                "At the bottom – «Jot down». Write the way you speak: «call the client on Friday at 3pm» – the date and time get understood."),
            tr("Полоска сверху показывает, влезает ли день в свободные часы.", "The strip on top shows whether the day fits your free hours.")))
        1 -> Intro("i.tasks2", "folder", tr("Все дела", "All tasks"), listOf(
            tr("Все дела по разделам: входящие, скоро, без даты, жду ответа, отложено. Нажми на раздел, чтобы свернуть или раскрыть.",
                "Everything by section: inbox, upcoming, no date, waiting, put off. Tap a section to fold it."),
            tr("Кнопка справа сверху меняет вид: лотки «срочно – важно», доска, месяц или табель свободных часов.",
                "The button at the top right changes the view: urgent/important trays, a board, the month or the timesheet.")))
        2 -> Intro("i.time", "clockmaker", tr("Время", "Time"), listOf(
            tr("Засеки время на дело, клиента и этап – одной кнопкой здесь или на карточке дела. Часы идут, даже если закрыть приложение.",
                "Time a task, a client and a stage – one button here or on a task's card. The clock runs even with the app closed."),
            tr("Пока часы идут, питомец клиента работает, а учтённые часы растят его.", "While the clock runs the client's pet works, and the hours grow it."),
            tr("Внизу – часы по клиентам и этапам, с деньгами, если указать ставку в папке. Таблицу можно выгрузить для счёта.",
                "Below – the hours by client and stage, with money if the folder has a rate. The table exports for an invoice.")))
        else -> Intro("i.office", "accountant", tr("Контора", "The office"), listOf(
            tr("Здесь живут сотрудники. Они вылупляются, когда их работа впервые понадобится, и растут от сделанных дел.",
                "The staff live here. They hatch when their kind of work first comes up and grow as things get done."),
            tr("Летучка утром, планёрка в пятницу, задания за скрепки, лавка с мебелью – всё под картинкой.",
                "The morning briefing, the Friday review, tasks for paperclips, the furniture shop – all under the picture.")))
    }
    is Screen.TaskEdit -> Intro("i.task", "secretary", tr("Карточка дела", "A task's card"), listOf(
        tr("«К сроку» – сделать до дня, «Отложить» – убрать до нужного месяца: Архивариус сам вернёт дело на стол.", "«Due» – done by a day; «Shelf» – put away till a month: the Archivist brings it back himself."),
        tr("Оценка времени нужна Табелю: так видно, влезает ли день.", "The time estimate feeds the timesheet: that's how you see whether the day fits."),
        tr("«Жду ответа» – дела, которые ты кому-то поручил{|а}: напомню о них на пятничной планёрке.", "«Waiting» is for errands: the Courier brings them up at the Friday review.")))
    Screen.Briefing -> Intro("i.brief", "secretary", tr("Утренняя летучка", "The morning briefing"), listOf(
        tr("Сначала входящие – по одному: день, лоток, папка или в корзину.", "First the inbox, one at a time: a day, a tray, a folder, or the basket."),
        tr("Потом – влезает ли сегодняшний план в свободные часы.", "Then – does today's plan fit the free hours."),
        tr("И трудное дело дня: самое неприятное, которое лучше сделать первым.", "And the hardest task of the day: best done first.")))
    Screen.Review -> Intro("i.review", "accountant", tr("Пятничная планёрка", "The Friday review"), listOf(
        tr("Итоги недели, хвосты, поручения, архив и главное на следующую неделю.", "The week's totals, the overdue tails, errands, the archive and what matters next week."),
        tr("Десять минут в пятницу – и в понедельник не надо вспоминать, на чём остановились.", "Ten minutes on Friday – and on Monday there's no need to remember where you stopped.")))
    else -> null
}

/** The introduction as a card sliding up over the screen; «Понятно» stores its id in Settings.seen. */
@Composable
fun IntroSheet(intro: Intro) {
    val c = LocalContext.current.container
    fun done() = c.write { settings.update { it.copy(seen = it.seen + intro.id) } }
    BackHandler { done() }
    val a = remember(intro.id) { Animatable(0f) }
    LaunchedEffect(intro.id) { a.animateTo(1f, tween(320)) }
    Box(Modifier.fillMaxSize().background(Color(0x99000000).copy(alpha = .6f * a.value)).tap {}, contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().offset(y = ((1 - a.value) * 220).dp).alpha(a.value).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(C.bg)
            .navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Creature(intro.kind, 4, 96.dp)
                Text(Say.g(intro.title), style = T.h2, modifier = Modifier.weight(1f).padding(start = 6.dp, bottom = 14.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                intro.points.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(C.accSoft), contentAlignment = Alignment.Center) { Text("${i + 1}", style = T.smallB.copy(color = C.acc)) }
                        Spacer(Modifier.width(10.dp))
                        Text(Say.g(s), style = T.body, modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Btn(tr("Понятно", "Got it"), Modifier.fillMaxWidth()) { done() }
        }
    }
}
