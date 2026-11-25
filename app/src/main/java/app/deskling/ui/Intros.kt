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
        0 -> Intro("i.home", "secretary", tr("Это ваша контора", "This is your office"), listOf(
            tr("Синяя чернильница внизу – «Записать». Говорите или пишите как есть: «позвонить заказчику в пятницу в 15:00» – дата и время поймутся сами.",
                "The blue inkwell below is «Jot down». Say or type it as it is: «call the client on Friday at 3pm» – the date and time get understood by themselves."),
            tr("Утром – летучка: разбираем входящие, проверяем, влезает ли день, и выбираем трудное дело дня – самое неприятное, которое лучше сделать первым.",
                "In the morning – the briefing: sort the inbox, check the day fits, and pick the hardest task of the day – best done first."),
            tr("Сотрудники вылупляются, когда их работа впервые понадобится, и растут от сделанных дел. Нажмите на любого – откроется личное дело.",
                "Staff hatch when their kind of work first comes up and grow as things get done. Tap anyone to open their file."),
            tr("Скрепки за дела, летучки и честные дни тратятся в лавке на обстановку конторы.", "Paperclips from tasks, briefings and honest days buy furniture in the shop.")))
        1 -> Intro("i.tasks", "folder", tr("Дела", "Tasks"), listOf(
            tr("Ящички сверху – списки: сегодня, входящие, скоро, без даты, жду ответа, отложено, когда-нибудь.", "The drawers on top are the lists: today, inbox, upcoming, anytime, waiting, shelved, someday."),
            tr("Цветные закладки – папки-проекты. У каждой свой делопроизводитель, он растёт с делами папки.", "The coloured tabs are project folders. Each has its own clerk, who grows with the folder's tasks."),
            tr("Квадратик слева – поставить печать «Исполнено».", "The little box on the left stamps it «Done».")))
        2 -> Intro("i.desk", "clockmaker", tr("Стол", "The desk"), listOf(
            tr("Лотки – матрица Эйзенхауэра: горит, главное, поручить, мелочи.", "Trays are Eisenhower's matrix: on fire, what matters, hand off, small stuff."),
            tr("Доска – канбан: ждёт, в работе, готово. Можно для каждой папки отдельно.", "The board is kanban: to do, doing, done. One per folder if you like."),
            tr("Табель – обратный календарь: сначала вычитаем сон, еду, дорогу и отдых, и видно, сколько на самом деле свободно. Если план не влезает – Часовщик поставит штамп и предложит перенести лишнее.",
                "The timesheet is a reverse calendar: sleep, meals, the commute and rest come out first, and you see what's really free. If the plan won't fit, the Clockmaker stamps it and offers to move the extra.")))
        else -> Intro("i.staff", "accountant", tr("Штат", "The staff"), listOf(
            tr("Шесть должностей: секретарь, курьер, архивариус, часовщик, счетовод и сторож. Пустые – это вакансии, вылупятся сами.", "Six posts: secretary, courier, archivist, clockmaker, accountant and watchman. Empty ones are vacancies – they'll hatch by themselves."),
            tr("Печати – за сделанное, трудные дела первыми, честные дни, вечера дома вовремя и многое другое.", "Stamps – for work done, hardest tasks first, honest days, evenings home on time and more."),
            tr("Отчёт – неделя против прошлой, двенадцать недель и открытка, чтобы поделиться.", "The report – this week against the last, twelve weeks, and a card to share.")))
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
