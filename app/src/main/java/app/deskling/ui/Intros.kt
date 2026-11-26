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
        0 -> Intro("i.today3", "secretary", tr("Сегодня", "Today"), listOf(
            tr("На столе одна карточка – дело, которое делать сейчас. Остальные лежат в стопке под ней.", "One card on the desk – the task to do now. The rest lie in the pile under it."),
            tr("«Исполнено» или смахнуть вправо – дело сделано, поднимется следующее. «Потом» или влево – карточка уйдёт под стопку.",
                "«Done» or swipe right – the next card comes up. «Later» or swipe left – it goes under the pile."),
            tr("Внизу – «Записать дело». Пишите как говорите: «позвонить заказчику в пятницу в 15:00» – дата и время поймутся сами.",
                "At the bottom – «Jot down». Write the way you speak: «call the client on Friday at 3pm» – the date and time get understood.")))
        1 -> Intro("i.tasks4", "folder", tr("Дела", "Tasks"), listOf(
            tr("Сверху – питомцы папок. Нажми на питомца – останутся только дела этой папки, ещё раз – снова все.",
                "On top – the folders' pets. Tap one to see only that folder's tasks, again to see all."),
            tr("Ниже – вкладки: входящие, сегодня, скоро, без даты, жду ответа, отложено. Число – сколько там дел.",
                "Below – tabs: inbox, today, upcoming, anytime, waiting, put off. The number is how many."),
            tr("Кнопка справа сверху показывает дела иначе: по важности, доской, на месяце или по свободным часам.",
                "The button at the top right shows the tasks another way: by importance, as a board, on a month, or against your free hours.")))
        2 -> Intro("i.time3", "clockmaker", tr("Время", "Time"), listOf(
            tr("Засеки время на любое дело – кнопкой ▶ здесь или на карточке дела. Папку (клиента или проект) и этап можно указать, а можно и нет. Часы идут, даже если закрыть приложение.",
                "Time a task, a client and a stage – the ▶ button here or on a task's card. The clock runs even with the app closed."),
            tr("Пока часы идут, питомец папки работает вместе с тобой, а учтённые часы растят его.", "While the clock runs the client's pet works, and the hours grow it."),
            tr("Круг – куда ушло время: каждая папка своим цветом, работа без папки – отдельно. Нажми на питомца – этапы, дела и записи. Для клиентов можно указать ставку в час – посчитаю деньги.",
                "The ring – where the time went, each client in its colour. Tap a pet for stages, tasks and entries. Set an hourly rate in the client's folder.")))
        else -> Intro("i.office", "accountant", tr("Контора", "The office"), listOf(
            tr("Здесь живут сотрудники. Они вылупляются, когда их работа впервые понадобится, и растут от сделанных дел.",
                "The staff live here. They hatch when their kind of work first comes up and grow as things get done."),
            tr("Летучка утром, планёрка в пятницу, задания за скрепки, лавка с мебелью – всё под картинкой.",
                "The morning briefing, the Friday review, tasks for paperclips, the furniture shop – all under the picture.")))
    }
    is Screen.TaskEdit -> Intro("i.task2", "secretary", tr("Карточка дела", "A task's card"), listOf(
        tr("Каждая строка – вопрос о деле: когда, насколько важно, сколько займёт. Нажми на строку, чтобы ответить.",
            "Each line is a question about the task: when, how important, how long. Tap a line to answer it."),
        tr("«Трудное дело дня» – самое неприятное. Отметь его, и утро начнётся с него: потом станет легче.",
            "«Hardest task of the day» – the one you dread. Mark it and the day starts with it: then it gets easier."),
        tr("Кнопка ▶ внизу засекает время на это дело.", "The ▶ button at the bottom times this task.")))
    is Screen.FolderPage -> Intro("i.folder", "folder", tr("Папка", "A folder"), listOf(
        tr("Папка – клиент или проект. У неё свой питомец: он растёт от сделанных дел и учтённых часов.",
            "A folder is a client or a project. It has its own pet that grows from tasks done and hours logged."),
        tr("Когда проект закончен, закрой папку – питомец останется в альбоме сотрудников.", "When the project is over, close the folder – the pet stays in the staff album.")))
    is Screen.ShelfPage -> null
    Screen.Briefing -> Intro("i.brief", "secretary", tr("Утренняя летучка", "The morning briefing"), listOf(
        tr("Сначала входящие – по одному: день, важность, папка или в корзину.", "First the inbox, one at a time: a day, how important, a folder, or the basket."),
        tr("Потом – влезает ли сегодняшний план в свободные часы.", "Then – does today's plan fit the free hours."),
        tr("И трудное дело дня: самое неприятное, которое лучше сделать первым.", "And the hardest task of the day: best done first.")))
    Screen.Review -> Intro("i.review", "accountant", tr("Пятничная планёрка", "The Friday review"), listOf(
        tr("Итоги недели, хвосты, поручения, архив и главное на следующую неделю.", "The week's totals, the overdue tails, errands, the archive and what matters next week."),
        tr("Десять минут в пятницу – и в понедельник не надо вспоминать, на чём остановились.", "Ten minutes on Friday – and on Monday there's no need to remember where you stopped.")))
    Screen.Staff -> Intro("i.staff", "watchman", tr("Штат", "Staff"), listOf(
        tr("Все сотрудники конторы и их звания. Каждый растёт от своей работы: Секретарь – от сделанных дел, Часовщик – от честных дней и учтённых часов.",
            "Everyone in the office and their ranks. Each grows from their own work: the Secretary from tasks done, the Clockmaker from honest days and logged hours."),
        tr("Печати – награды за привычки: трудное дело с утра, работа без переработок, свободные выходные.",
            "Stamps are awards for habits: the hard task first, work without overtime, free weekends.")))
    Screen.Shop -> Intro("i.shop", "accountant", tr("Лавка", "The shop"), listOf(
        tr("Скрепки даются за сделанные дела, задания и учтённые часы. Здесь на них покупается мебель для конторы.",
            "Paperclips come from tasks done, quests and logged hours. Here they buy furniture for the office."),
        tr("Новые вещи открываются с разрядом конторы.", "New things open up as the office grows.")))
    Screen.Routine -> Intro("i.routine", "clockmaker", tr("Ваш день", "Your day"), listOf(
        tr("Сколько вы спите, едите, едете и отдыхаете. Это вычитается из суток – остаётся время, на которое реально можно планировать.",
            "How long you sleep, eat, commute and rest. It comes out of the day – what's left is the time you can really plan."),
        tr("Если дел больше, чем свободных часов, я скажу заранее и предложу перенести лишнее.", "If there are more tasks than free hours, I'll say so in advance and offer to move the extra.")))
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
