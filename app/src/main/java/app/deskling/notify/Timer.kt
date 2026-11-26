package app.deskling.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.deskling.MainActivity
import app.deskling.R
import app.deskling.container
import app.deskling.data.Spent
import app.deskling.domain.Lang
import app.deskling.domain.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The running stopwatch as a quiet notification that can't be swiped away: what is being counted, for whom,
 * the time ticking by itself (the system's chronometer), and a «Стоп» button.
 */
object Timer {
    private const val CH = "timer"
    private const val ID = 77
    const val STOP = "app.deskling.STOP_TIMER"

    @SuppressLint("MissingPermission")
    suspend fun show(ctx: Context, sp: Spent) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        Lang.ru = ctx.resources.configuration.locales[0].language == "ru"
        val c = ctx.container
        val task = if (sp.taskId > 0) c.dao.task(sp.taskId) else null
        val folder = c.dao.folderList().firstOrNull { it.id == sp.folderId }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, tr("Секундомер", "Stopwatch"), NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getBroadcast(ctx, 7, Intent(ctx, TimerReceiver::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = PendingIntent.getActivity(ctx, 7, Intent(ctx, MainActivity::class.java).putExtra("timer", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = task?.title ?: folder?.title ?: tr("Работа", "Work")
        val sub = listOfNotNull(folder?.takeIf { task != null }?.title, sp.phase.takeIf { it.isNotBlank() }).joinToString(" · ")
        val n = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle(title)
            .setContentText(sub.ifEmpty { (folder?.name ?: tr("Секретарь", "The Secretary")) + tr(" засекает время", " is timing it") })
            .setWhen(sp.start).setUsesChronometer(true).setShowWhen(true).setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH).setContentIntent(open)
            .addAction(0, tr("Стоп", "Stop"), stop).build()
        NotificationManagerCompat.from(ctx).notify(ID, n)
    }

    fun cancel(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID)

    /** After a restart or an update: the stopwatch is still running in the table, show it again. */
    suspend fun restore(ctx: Context) { ctx.container.dao.running()?.let { show(ctx, it) } }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action != Timer.STOP) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch { try { ctx.container.stopTimer(quiet = true) } finally { pending.finish() } }
    }
}
