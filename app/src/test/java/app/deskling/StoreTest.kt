package app.deskling

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import app.deskling.data.Backup
import app.deskling.data.Db
import app.deskling.data.Settings
import app.deskling.data.Task
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** What 1.8.0 keeps: the old database opens with its tasks, a copy carries the new fields, the actions leave the right marks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StoreTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test fun theOldDatabaseOpensWithItsTasks() { pump {
        val f = ctx.getDatabasePath("deskling.db"); f.parentFile!!.mkdirs(); f.delete()
        SQLiteDatabase.openOrCreateDatabase(f, null).use { db ->
            val j = JSONObject(File("schemas/app.deskling.data.Db/5.json").readText()).getJSONObject("database")
            val e = j.getJSONArray("entities")
            for (i in 0 until e.length()) e.getJSONObject(i).let { db.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", it.getString("tableName"))) }
            j.getJSONArray("setupQueries").let { q -> for (i in 0 until q.length()) db.execSQL(q.getString(i)) }
            val cols = e.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.first { it.getString("tableName") == "Task" } }.getJSONArray("fields")
            val names = (0 until cols.length()).map { cols.getJSONObject(it) }
            db.execSQL("INSERT INTO Task (" + names.joinToString { "`" + it.getString("columnName") + "`" } + ") VALUES (" + names.joinToString {
                when { it.getString("columnName") == "title" -> "'Отчёт'"; it.getString("columnName") == "waitFor" -> "'Петров'"; it.getString("affinity") == "TEXT" -> "''"; it.getString("columnName") == "id" -> "7"; else -> "0" } } + ")")
            db.version = 5
        }
        val room = Db.create(ctx)
        val t = room.dao().task(7)!!
        assertEquals("Отчёт", t.title); assertTrue(t.awaits); assertEquals("", t.frogStep); assertEquals(0L, t.nudge)
        room.close()
    } }

    @Test fun aCopyCarriesTheNewFields() {
        val t = Task(id = 3, title = "а", created = 1, waitFor = "Аня", nudge = 55, answered = 20800, frog = 9, frogStep = "шаг", skips = "20801,20815")
        val b = Backup(listOf(t), emptyList(), Settings(stepFrogs = setOf(20790L)), emptyList(), emptyList())
        val out = java.io.ByteArrayOutputStream().also { Backup.write(ctx, it, b) }.toByteArray()
        val r = Backup.read(out.inputStream())
        assertEquals(t, r.tasks.single()); assertEquals(setOf(20790L), r.settings.stepFrogs)
    }

    @Test fun theActionsLeaveTheRightMarks() { pump {
        val c = ApplicationProvider.getApplicationContext<DeskApp>().container
        val d = c.clock()
        val t = c.saveTask(Task(title = "Экспертиза", created = 0, inbox = false, day = d + 4).withItems(listOf("звонок" to false, "письмо" to false), mapOf("звонок" to d)))
        c.setFrog(t, "звонок")
        val f = c.dao.task(t.id)!!
        assertEquals(d + 4, f.day); assertEquals("звонок", f.frogStep)
        c.tickStep(f, "звонок"); assertEquals(setOf(d), c.settings.now().stepFrogs)
        c.toggleStep(c.dao.task(t.id)!!, "звонок"); assertTrue(c.settings.now().stepFrogs.isEmpty())
        c.tickStep(c.dao.task(t.id)!!, "звонок")
        // another hardest thing the same day doesn't take the first one back
        val o = c.saveTask(Task(title = "Другое", created = 0, inbox = false, day = d)); c.setFrog(o)
        assertEquals(setOf(d), c.settings.now().stepFrogs); assertEquals("", c.dao.task(t.id)!!.frogStep)
        // skipping keeps the task itself and doesn't count as done
        val r = c.saveTask(Task(title = "Урок", created = 0, inbox = false, day = d, repeat = "w"))
        c.skipDay(r, d + 7); c.skipOnce(c.dao.task(r.id)!!)
        val n = c.dao.task(r.id)!!
        assertEquals(d + 14, n.day); assertTrue(n.open); assertEquals(1, c.dao.taskList().count { it.title == "Урок" })
        val w = c.saveTask(Task(title = "Договор", created = 0, inbox = false, waitFor = "Петров", nudge = c.at(d, 0)))
        assertEquals(1, c.book().nudges.size); c.answer(w); assertEquals(0, c.book().nudges.size)
    } }

    @Test fun theAlarmAsksAboutTheAnswer() { pump {
        val c = ApplicationProvider.getApplicationContext<DeskApp>().container
        org.robolectric.Shadows.shadowOf(ctx as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val nm = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java))
        val am = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.AlarmManager::class.java))
        val t = c.saveTask(Task(title = "Договор", created = 0, inbox = false, waitFor = "Петров", nudge = c.at(c.clock() + 1, 540)))
        assertEquals(t.nudge, am.scheduledAlarms.single().triggerAtTime)
        val id = app.deskling.notify.Alarms.nudgeId(t.id)
        app.deskling.notify.Alarms.showNudge(ctx, t, "Курьер")
        val n = nm.getNotification(id)
        assertTrue(n.extras.getString("android.title")!!.contains("Петров")); assertEquals(2, n.actions.size)
        // answered: neither the alarm nor the notification is left
        c.answer(t)
        assertTrue(am.scheduledAlarms.isEmpty()); assertEquals(null, nm.getNotification(id))
    } }
}
