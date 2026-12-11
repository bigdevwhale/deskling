package app.deskling.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.deskling.container
import app.deskling.data.Memo
import app.deskling.domain.Book
import app.deskling.domain.dayOf
import app.deskling.domain.fmtDay
import app.deskling.domain.tr
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Field
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Popup
import app.deskling.ui.components.Section
import app.deskling.ui.components.tap
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/**
 * Notes that are not tasks (#42): short slips pinned in a folder or to one of its tasks – a figure, a detail, a thought
 * («объём: 12 а. л.», «звонила редактор»). [taskId] 0: the folder's page, where a slip may be pinned to an open task;
 * else a task's page, where the slips are that task's.
 */
@Composable
fun Memos(b: Book, folderId: Long, taskId: Long = 0) {
    val c = LocalContext.current.container
    val list = if (taskId != 0L) b.memosOn(taskId) else b.memosOf(folderId)
    var text by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf(0L) }
    var open by remember { mutableStateOf<Memo?>(null) }
    val tasks = if (taskId == 0L && folderId != 0L) b.open.filter { it.folderId == folderId } else emptyList()
    Section(tr("Записки", "Notes"))
    if (list.isEmpty()) Text(if (taskId != 0L) tr("Детали, цифры, мысли – всё, что не дело: «объём – 12 а. л.», «звонила редактор».", "Details, figures, thoughts – whatever isn't a task: «length – 80k words», «the editor called».")
        else tr("Записки к проекту – не дела: детали, цифры, мысли. Можно приколоть к делу.", "Notes on the project that aren't tasks: details, figures, thoughts. Pin one to a task if you like."), style = T.small)
    list.forEach { m ->
        Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).background(C.goldSoft).tap { open = m }.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(m.text, style = T.hand.copy(color = C.ink))
            val on = if (taskId == 0L && m.taskId != 0L) b.byId[m.taskId]?.title else null
            Text(fmtDay(dayOf(m.at)) + (on?.let { " · → $it" } ?: ""), style = T.tiny.copy(color = C.mute))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(text, { text = it }, tr("Записка…", "A note…"), Modifier.weight(1f), single = false)
        Btn(tr("Приколоть", "Pin"), small = true, enabled = text.isNotBlank()) {
            val m = Memo(folderId = folderId, taskId = if (taskId != 0L) taskId else pin, text = text, at = System.currentTimeMillis())
            c.write { saveMemo(m) }; text = ""; pin = 0
        }
    }
    // on the folder's page: to which of its tasks, if any
    if (tasks.isNotEmpty() && text.isNotBlank()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (listOf(0L to tr("к папке", "to the folder")) + tasks.map { it.id to it.title }).forEach { (id, title) ->
            val on = pin == id
            Text(title, style = T.smallB.copy(color = if (on) C.bg else C.ink), maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(50))
                .background(if (on) C.acc else C.card).border(1.dp, if (on) C.acc else C.line, RoundedCornerShape(50)).tap { pin = id }.padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
    open?.let { m ->
        var t by remember(m.id) { mutableStateOf(m.text) }
        Popup({ open = null }) {
            Text(tr("Записка", "Note"), style = T.h2)
            Field(t, { t = it }, tr("Записка…", "A note…"), Modifier.fillMaxWidth().padding(top = 10.dp), single = false)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ghost(tr("Удалить", "Delete"), Modifier.weight(1f), color = C.bad) { c.write { deleteMemo(m) }; open = null }
                Btn(tr("Сохранить", "Save"), Modifier.weight(1f)) { c.write { saveMemo(m.copy(text = t)) }; open = null }
            }
        }
    }
}
