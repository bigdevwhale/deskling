package app.deskling.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import app.deskling.domain.Ev
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The phone calendar, read only: the Табель takes meetings out of the free hours. Nothing is written there;
 * a task goes into the calendar only through the calendar app's own «add event» screen.
 */
object Cal {
    fun allowed(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Timed (not all-day) events between [from] and [to] (days), cut into the days they cover. */
    fun events(ctx: Context, from: Long, to: Long): Map<Long, List<Ev>> {
        if (!allowed(ctx)) return emptyMap()
        val z = ZoneId.systemDefault()
        val a = LocalDate.ofEpochDay(from).atStartOfDay(z).toInstant().toEpochMilli()
        val b = LocalDate.ofEpochDay(to + 1).atStartOfDay(z).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, a); ContentUris.appendId(it, b) }.build()
        val out = HashMap<Long, MutableList<Ev>>()
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.TITLE,
                CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.AVAILABILITY), null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(3) == 1 || c.getInt(4) == CalendarContract.Events.AVAILABILITY_FREE) continue
                    val s = Instant.ofEpochMilli(c.getLong(0)).atZone(z); val e = Instant.ofEpochMilli(c.getLong(1)).atZone(z)
                    var d = s.toLocalDate()
                    while (!d.isAfter(e.toLocalDate())) {
                        val day = d.toEpochDay()
                        if (day in from..to) {
                            val f = if (d == s.toLocalDate()) s.hour * 60 + s.minute else 0
                            val t = if (d == e.toLocalDate()) e.hour * 60 + e.minute else 1440
                            if (t > f) out.getOrPut(day) { ArrayList() } += Ev(day, f, t, c.getString(2).orEmpty())
                        }
                        d = d.plusDays(1)
                    }
                }
            }
        }
        return out
    }
}
