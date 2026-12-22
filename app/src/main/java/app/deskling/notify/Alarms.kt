package app.deskling.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.deskling.MainActivity
import app.deskling.R
import app.deskling.container
import app.deskling.data.Task
import app.deskling.domain.Book
import app.deskling.domain.Lang
import app.deskling.domain.Say
import app.deskling.domain.count
import app.deskling.domain.hm
import app.deskling.domain.today
import app.deskling.domain.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.concurrent.TimeUnit

private fun allowed(ctx: Context) = android.os.Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
private fun lang(ctx: Context) { Lang.ru = ctx.resources.configuration.locales[0].language == "ru" }
private fun open(ctx: Context, task: Long = 0) = PendingIntent.getActivity(ctx, task.toInt(), Intent(ctx, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { if (task > 0) putExtra("task", task) }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

/**
 * Reminders: one alarm per task with [Task.remind] in the future. Exact when the phone allows it, else as close as it lets.
 * The notification has «Готово» and «Через час».
 */
object Alarms {
    const val CH = "remind"
    private const val ACTION = "app.deskling.REMIND"
    /** Time to ask about an answer that hasn't come (#52). */
    const val NUDGE = "app.deskling.NUDGE"

    private fun pi(ctx: Context, id: Long, action: String = ACTION, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT) =
        PendingIntent.getBroadcast(ctx, id.toInt(), Intent(ctx, RemindReceiver::class.java).setAction(action).putExtra("id", id), flags or PendingIntent.FLAG_IMMUTABLE)

    @SuppressLint("ScheduleExactAlarm") // canScheduleExactAlarms() is checked
    fun sync(ctx: Context, t: Task) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val on = t.open && !t.dropped
        fun set(at: Long, p: PendingIntent) {
            if (at <= System.currentTimeMillis()) { am.cancel(p); return }
            runCatching {
                if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
            }
        }
        set(if (on) t.remind else 0, pi(ctx, t.id))
        set(if (on && t.awaits) t.nudge else 0, pi(ctx, t.id, NUDGE))
        if (!on || !t.awaits) NotificationManagerCompat.from(ctx).cancel(nudgeId(t.id))
    }
    fun cancel(ctx: Context, id: Long) {
        ctx.getSystemService(AlarmManager::class.java)?.let { it.cancel(pi(ctx, id)); it.cancel(pi(ctx, id, NUDGE)) }
    }
    fun nudgeId(id: Long) = id.toInt() + 500_000

    /** «Петров не ответил?» – with «Ответ получен» and «Спрошу завтра» (#52). */
    @SuppressLint("MissingPermission") // allowed() checks it
    fun showNudge(ctx: Context, t: Task, by: String) {
        if (!allowed(ctx)) return
        lang(ctx)
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CH, tr("Напоминания", "Reminders"), NotificationManager.IMPORTANCE_HIGH))
        val n = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle(tr("Ждём ответа: ", "Waiting for: ") + t.people.joinToString(", "))
            .setContentText(tr("Ответа ещё нет? Пора уточнить – «${t.title}»", "No answer yet? Time to ask – «${t.title}»")).setSubText(by)
            .setContentIntent(open(ctx, t.id)).setAutoCancel(true).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, tr("Ответ получен", "Answered"), pi(ctx, t.id, ANSWERED)).addAction(0, tr("Спрошу завтра", "Ask tomorrow"), pi(ctx, t.id, ASK_LATER)).build()
        NotificationManagerCompat.from(ctx).notify(nudgeId(t.id), n)
    }
    const val ANSWERED = "app.deskling.ANSWERED"
    const val ASK_LATER = "app.deskling.ASK_LATER"
    suspend fun syncAll(ctx: Context) { ctx.container.dao.taskList().forEach { sync(ctx, it) } }

    @SuppressLint("MissingPermission") // allowed() checks it
    fun show(ctx: Context, t: Task, by: String) {
        if (!allowed(ctx)) return
        lang(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, tr("Напоминания", "Reminders"), NotificationManager.IMPORTANCE_HIGH))
        fun act(a: String) = PendingIntent.getBroadcast(ctx, (t.id * 10 + a.length).toInt(), Intent(ctx, RemindReceiver::class.java).setAction(a).putExtra("id", t.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val text = listOfNotNull(if (t.time >= 0) hm(t.time) else null, t.waitFor.takeIf { t.awaits }?.let { tr("ждём: $it", "waiting for: $it") }, t.note.takeIf { it.isNotBlank() }).joinToString(" · ")
        val n = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle(t.title)
            .setContentText(text.ifEmpty { tr("$by напоминает", "$by reminds you") }).setSubText(by)
            .setContentIntent(open(ctx, t.id)).setAutoCancel(true).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, tr("Готово", "Done"), act(DONE)).addAction(0, tr("Через час", "In an hour"), act(LATER)).build()
        NotificationManagerCompat.from(ctx).notify(t.id.toInt() + 1000, n)
    }

    const val DONE = "app.deskling.DONE"
    const val LATER = "app.deskling.LATER"
}

/** The alarm went off, or one of its buttons was pressed. */
class RemindReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val id = i.getLongExtra("id", 0); if (id == 0L) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val c = ctx.container
                val t = c.dao.task(id) ?: return@launch
                when (i.action) {
                    Alarms.DONE -> { c.complete(t); NotificationManagerCompat.from(ctx).cancel(id.toInt() + 1000) }
                    Alarms.LATER -> { c.saveTask(t.copy(remind = System.currentTimeMillis() + 3_600_000L)); NotificationManagerCompat.from(ctx).cancel(id.toInt() + 1000) }
                    Alarms.ANSWERED -> c.answer(t) // saving it takes the notification away
                    Alarms.ASK_LATER -> { c.askOn(t, today() + 1); NotificationManagerCompat.from(ctx).cancel(Alarms.nudgeId(id)) }
                    Alarms.NUDGE -> if (t.open && !t.dropped && t.awaits) {
                        lang(ctx)
                        Alarms.showNudge(ctx, t, c.settings.now().names["courier"] ?: app.deskling.domain.Staff.byId["courier"]?.defaultName ?: "")
                    }
                    else -> if (t.open && !t.dropped) {
                        lang(ctx)
                        val s = c.settings.now()
                        Alarms.show(ctx, t, s.names["secretary"] ?: tr("Тесёмка", "Tassel"))
                    }
                }
            } finally { pending.finish() }
        }
    }
}

/** After a restart the alarms are gone: set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action != Intent.ACTION_BOOT_COMPLETED && i.action != Intent.ACTION_MY_PACKAGE_REPLACED && i.action != "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED") return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch { try { Alarms.syncAll(ctx); Timer.restore(ctx) } finally { pending.finish() } }
    }
}

/**
 * The daily notes, checked every hour: the morning list at opening time (with what the Archivist brought back),
 * and the Watchman's word at closing time when work is still going. Each at most once a day.
 */
class Daily(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        val s = c.settings.now()
        if (!s.onboarded) return Result.success()
        lang(applicationContext); Say.fem = s.fem
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        val t = today()
        val b = Book(c.dao.taskList(), c.dao.folderList(), s, t, now)
        val r = s.routine
        if (s.digest && b.workday(t) && now in r.open - 30 until r.open + 120 && s.sent["morning"] != t) {
            c.settings.update { it.copy(sent = it.sent + ("morning" to t)) }
            val back = b.open.filter { b.returned(it) && it.id !in s.returned }
            if (back.isNotEmpty()) c.settings.update { it.copy(returned = it.returned + back.map { x -> x.id }) }
            val list = b.todayList
            if (list.isNotEmpty() || b.inbox.isNotEmpty() || back.isNotEmpty()) {
                val sh = b.sheet(t)
                val lines = buildList {
                    add(tr("Сегодня ${count(list.size, "дело", "дела", "дел", "task", "tasks")}", "Today: ${count(list.size, "дело", "дела", "дел", "task", "tasks")}") +
                        if (!sh.fits) tr(" – не влезает, разгрузи табель", " – it doesn't fit, unload the timesheet") else "")
                    b.frog?.takeIf { it.open }?.let { add(tr("Трудное дело дня: ${b.frogTitle}", "Hardest task: ${b.frogTitle}")) }
                    if (back.isNotEmpty()) add(tr("Архивариус вернул отложенное: ", "The Archivist brought back: ") + back.joinToString(", ") { it.title })
                    if (b.inbox.isNotEmpty()) add(tr("Во входящих: ${b.inbox.size}", "In the inbox: ${b.inbox.size}"))
                }
                note(applicationContext, 1, "morning", tr("Утренняя летучка", "Morning briefing"), tr("Летучка", "Briefing"),
                    (s.names["secretary"] ?: tr("Тесёмка", "Tassel")) + ": " + lines.first(), lines.joinToString("\n"))
            }
        }
        if (s.closing && b.workday(t) && now in r.close until r.close + 90 && s.sent["closing"] != t) {
            c.settings.update { it.copy(sent = it.sent + ("closing" to t)) }
            // an evening thing off the clock (#34) isn't «left» when the office closes
            val left = b.todayList.count { !it.off }
            val doneN = b.doneToday.size
            // before days off the Watchman says when work goes on – «до понедельника», not «до завтра» (#11)
            val rest = b.restAhead
            val text = if (doneN > 0) Say.g(tr("Сделано ${count(doneN, "дело", "дела", "дел", "", "")}. Остальное подождёт ${b.tillNext} – контора закрывается.", "${doneN} done. The rest can wait ${b.tillNext} – the office is closing.") +
                    if (rest) tr(" Хороших выходных!", " Have a good rest!") else "")
                else if (rest) tr("Контора закрывается. Хороших выходных – ${b.tillNext}!", "The office is closing. Have a good rest – see you ${b.tillNext.removePrefix("till ")}!")
                else tr("Контора закрывается. Завтра будет новый день.", "The office is closing. Tomorrow is another day.")
            note(applicationContext, 2, "closing", tr("Конец рабочего дня", "End of the working day"), tr("Сторож", "Watchman"),
                (s.names["watchman"] ?: tr("Ключник", "Keys")) + ": " + text, if (left > 0) text + tr(" ${b.forNext.replaceFirstChar { it.uppercase() }} осталось: $left.", " Left ${b.forNext}: $left.") else text)
        }
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("daily", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<Daily>(1, TimeUnit.HOURS).build())
        }
        @SuppressLint("MissingPermission") // allowed() checks it
        fun note(ctx: Context, id: Int, ch: String, chName: String, title: String, text: String, big: String) {
            if (!allowed(ctx)) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(ch, chName, NotificationManager.IMPORTANCE_DEFAULT))
            val n = NotificationCompat.Builder(ctx, ch).setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(big)).setContentIntent(open(ctx)).setAutoCancel(true).build()
            NotificationManagerCompat.from(ctx).notify(id, n)
        }
    }
}
