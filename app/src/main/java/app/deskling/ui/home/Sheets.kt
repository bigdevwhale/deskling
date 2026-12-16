package app.deskling.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deskling.container
import app.deskling.domain.Book
import app.deskling.domain.Grow
import app.deskling.domain.Member
import app.deskling.domain.Quest
import app.deskling.domain.Quests
import app.deskling.domain.Say
import app.deskling.domain.Stamp
import app.deskling.domain.Stamps
import app.deskling.domain.tr
import app.deskling.ui.Nav
import app.deskling.ui.Screen
import app.deskling.ui.art.Creature
import app.deskling.ui.art.Glow
import app.deskling.ui.art.Pic
import app.deskling.ui.art.frameOf
import app.deskling.ui.components.Btn
import app.deskling.ui.components.Ghost
import app.deskling.ui.components.Icon
import app.deskling.ui.components.Icons
import app.deskling.ui.components.Popup
import app.deskling.ui.components.Sheet
import app.deskling.ui.components.card
import app.deskling.ui.theme.C
import app.deskling.ui.theme.T

/** Today's three, the week's three, a box of paperclips for each full set. */
@Composable
fun QuestsSheet(b: Book, onClose: () -> Unit) {
    val c = LocalContext.current.container
    Sheet(onClose) {
        Text(tr("Задания", "Tasks"), style = T.title)
        Text(tr("Делаются сами, пока ты работаешь. Нажми, чтобы забрать скрепки.", "They do themselves as you work. Tap to collect the paperclips."), style = T.small)
        listOf(false to Quests.today(b), true to Quests.week(b)).forEach { (weekly, list) ->
            Text(if (weekly) tr("НА НЕДЕЛЮ", "THIS WEEK") else tr("НА СЕГОДНЯ", "TODAY"), style = T.sec, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list.forEach { q -> QuestRow(b, q) { c.write { claim(Quests.key(q, b), q.reward); say(tr("+${q.reward} скрепок", "+${q.reward} paperclips")) } } }
                val all = list.isNotEmpty() && list.all { Quests.claimed(it, b) }
                val key = Quests.chestKey(weekly, b)
                val reward = if (weekly) Quests.CHEST_WEEK else Quests.CHEST_DAY
                Row(Modifier.fillMaxWidth().card(color = if (all && key !in b.s.claimed) C.goldSoft else C.card).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pic("ic_chest", 34.dp, grey = !all)
                    Text(if (key in b.s.claimed) tr("Коробка открыта", "Box opened") else tr("Коробка скрепок за все три: +$reward", "A box of paperclips for all three: +$reward"),
                        style = T.smallB, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    if (all && key !in b.s.claimed) Btn(tr("Открыть", "Open"), small = true) { c.write { claim(key, reward); say(tr("+$reward скрепок", "+$reward paperclips")) } }
                }
            }
        }
    }
}

@Composable
private fun QuestRow(b: Book, q: Quest, onClaim: () -> Unit) {
    val done = Quests.isDone(q, b); val claimed = Quests.claimed(q, b)
    Row(Modifier.fillMaxWidth().card().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(if (claimed) C.ok else if (done) C.accSoft else C.track), contentAlignment = Alignment.Center) {
            if (done || claimed) Icon(Icons.CHECK, if (claimed) C.accInk else C.acc, 16.dp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(q.title, style = T.body.copy(color = if (claimed) C.mute else C.ink))
            // how far a countable quest has got (#45)
            Quests.progress(q, b)?.takeIf { !claimed && !done }?.let { n ->
                Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(C.track)) {
                        Box(Modifier.fillMaxWidth(n.toFloat() / q.goal).fillMaxHeight().clip(CircleShape).background(C.acc))
                    }
                    Text(tr("$n из ${q.goal}", "$n of ${q.goal}"), style = T.tiny, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (done && !claimed) Btn("+${q.reward}", small = true, onClick = onClaim)
        else Row(verticalAlignment = Alignment.CenterVertically) { Pic("ic_clip", 18.dp, grey = true); Text("${q.reward}", style = T.tiny) }
    }
}

/** Something to celebrate: a member of staff hatched or promoted, or a new stamp. */
sealed class News {
    class Rank(val m: Member, val from: Int) : News()
    class NewStamps(val list: List<Stamp>) : News()
}

fun nextNews(b: Book): News? {
    b.staff.firstOrNull { it.hatched && it.stage > (b.s.ranks[it.key] ?: -1) }?.let { return News.Rank(it, b.s.ranks[it.key] ?: -1) }
    val fresh = b.stamps.filter { it.id !in b.s.stamps }
    if (fresh.isNotEmpty()) return News.NewStamps(fresh)
    return null
}

@Composable
fun NewsSheet(n: News, b: Book, nav: Nav) {
    val c = LocalContext.current.container
    when (n) {
        is News.Rank -> {
            val m = n.m
            fun ok() = c.write { told(rank = m.key to m.stage) }
            Popup(::ok) {
                Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.BottomCenter) {
                    if (m.stage >= Grow.GLOW) Glow(170.dp)
                    Creature(m.kind.id, frameOf(m.stage, cheer = true), 160.dp, shiny = m.shiny)
                }
                Text(if (n.from < 0) tr("Новый сотрудник!", "New member of staff!") else tr("Повышение!", "Promotion!"), style = T.title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Text(if (n.from < 0) Say.g(tr("${m.kind.title} ${m.name} вылупился и приступил к работе.", "${m.kind.title} ${m.name} has hatched and started work."))
                    else tr("${m.name} теперь ${Grow.name(m.stage).lowercase()}.", "${m.name} is now ${Grow.name(m.stage).lowercase()}."),
                    style = T.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                if (n.from < 0) Text(m.kind.about, style = T.small, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Spacer(Modifier.height(16.dp))
                Btn(tr("Отлично", "Great"), Modifier.fillMaxWidth()) { ok() }
                Ghost(tr("Личное дело", "Their file"), Modifier.fillMaxWidth().padding(top = 8.dp)) { ok(); nav.push(Screen.MemberPage(m.key)) }
            }
        }
        is News.NewStamps -> {
            fun ok() = c.write { told(stamps = Stamps.all.filter { it in b.stamps }.map { it.id }.toSet()) }
            Popup(::ok) {
                Text(if (n.list.size == 1) tr("Новая печать", "A new stamp") else tr("Новые печати", "New stamps"), style = T.title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                n.list.take(4).forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pic("stamp_${s.ladder.pic}", 64.dp)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(s.title, style = T.h3)
                            Text(s.ladder.what(s.goal), style = T.small)
                        }
                    }
                }
                if (n.list.size > 4) Text(tr("и ещё ${n.list.size - 4}", "and ${n.list.size - 4} more"), style = T.small)
                Text(tr("+5 скрепок за каждую", "+5 paperclips for each"), style = T.smallB.copy(color = C.gold), modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(16.dp))
                Btn(tr("В книгу печатей", "Into the stamp book"), Modifier.fillMaxWidth()) { ok() }
            }
        }
    }
}
