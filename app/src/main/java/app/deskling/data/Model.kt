package app.deskling.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * A project folder on the desk and its clerk. [species] is a clerk kind from Staff.clerks; [name] the clerk's name.
 * [color] is the folder's tab colour (RGB). A closed folder ([closed] day) keeps its clerk in the album.
 * [tags] group folders across projects («клиенты», «продвижение») for the time and the work done: comma-separated, see [tagList].
 */
@Entity
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val species: String,
    val name: String,
    val color: Long,
    val since: Long,             // the day it was opened
    val order: Int = 0,
    val closed: Long = 0,        // the day the project was finished, 0 = going
    val shiny: Boolean = false,
    val note: String = "",
    val rate: Int = 0,           // the client's price per hour, 0 not said
    val tags: String = "",
) {
    val tagList: List<String> get() = tagsOf(tags)
}

/** People as typed («Петров, бухгалтерия; Аня») into a clean list (#29). */
fun peopleOf(s: String): List<String> = s.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

/** Tags as typed («Клиенты, #продвижение ,клиенты») into a clean list: trimmed, no «#», no repeats whatever the case. */
fun tagsOf(s: String): List<String> = s.split(',', ';', '\n').map { it.trim().trimStart('#').trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

/**
 * A stretch of time spent on work: on a task (or none), for a folder's client (or none), at a stage of the job («дизайн», «правки»).
 * [end] 0 means the timer is still running.
 */
@Entity
data class Spent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long = 0,
    val folderId: Long = 0,
    val phase: String = "",
    val note: String = "",
    val start: Long,
    val end: Long = 0,
) {
    val running get() = end == 0L
    fun minutes(now: Long) = (((if (running) now else end) - start) / 60_000L).toInt().coerceAtLeast(0)
}

/**
 * A short note that is not a task (#42): a detail, a figure, a thought – «объём: 12 а. л.», «звонила редактор». It
 * belongs to a folder ([folderId], 0 none) and may be pinned to one of its tasks ([taskId], 0 none). [at] when written (ms).
 */
@Entity
data class Memo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val folderId: Long = 0,
    val taskId: Long = 0,
    val text: String,
    val at: Long,
)

/**
 * One piece of work. All the GTD lists, the trays and the board are views of these fields:
 *  - [inbox]: written down, not sorted at a briefing yet;
 *  - [day] (+ [time]): planned for that day; [deadline]: must be done by that day;
 *  - [shelf]: put off («отложено») until that day (the Archivist brings it back); [someday]: maybe one day;
 *  - [waitFor]: handed to someone or waiting for their answer (the Courier's);
 *  - [urgent]/[important]: the Eisenhower trays; [stage]: the board column (0 waiting, 1 in work);
 *  - [kind] 1 is a business trip from [day] to [until]; [checks] its packing list (or any task's checklist):
 *    one item per line, «1» or «0» first for done or not.
 * [done] is when it was finished (ms), 0 open; [dropped] means thrown away rather than done.
 * [tags] are the task's own tags (comma-separated, see [tagList]); it carries its folder's too, see Book.tags.
 */
@Entity
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val folderId: Long = 0,
    val created: Long,           // ms
    val inbox: Boolean = true,
    val day: Long = 0,
    val time: Int = -1,          // minutes after midnight, −1 none
    val deadline: Long = 0,
    val shelf: Long = 0,
    val someday: Boolean = false,
    val urgent: Boolean = false,
    val important: Boolean = false,
    val stage: Int = 0,
    val context: String = "",
    val estimate: Int = 0,       // minutes, 0 not said
    val waitFor: String = "",
    val kind: Int = 0,
    val until: Long = 0,
    val remind: Long = 0,        // ms of the reminder, 0 none
    val repeat: String = "",     // "" once, "d" daily, "wd" weekdays, "w" weekly, "m" monthly, "y" yearly
    val checks: String = "",
    val done: Long = 0,
    val doneDay: Long = 0,
    val frog: Long = 0,          // the day it was named the frog of the day
    val dropped: Boolean = false,
    val order: Int = 0,
    val tags: String = "",
    /** Off the clock (#34): an evening talk, a weekend lecture – work, but not overtime and no «stayed late» for the day. */
    @androidx.room.ColumnInfo(defaultValue = "0") val off: Boolean = false,
    /** When to ask about the answer waited for, if it hasn't come (ms), 0 never (#52). */
    @androidx.room.ColumnInfo(defaultValue = "0") val nudge: Long = 0,
    /** The day the answer came, 0 not yet (#52): [waitFor] stays, so it's known whose it was. */
    @androidx.room.ColumnInfo(defaultValue = "0") val answered: Long = 0,
    /** The hardest thing of the day is this step and not the whole task (#47); "" the task itself. Goes with [frog]. */
    @androidx.room.ColumnInfo(defaultValue = "") val frogStep: String = "",
    /** Dates of a repeating task called off one by one (#48), comma-separated epoch days. */
    @androidx.room.ColumnInfo(defaultValue = "") val skips: String = "",
) {
    /** Still waiting for somebody's answer. */
    val awaits get() = waitFor.isNotBlank() && answered == 0L
    val skipped: Set<Long> get() = skips.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
    /** The step named the hardest is done – ticked, or stamped with its task that day (#47). */
    val stepFrogEaten get() = frog > 0 && frogStep.isNotEmpty() && (doneDay == frog || steps.any { it.text == frogStep && it.done })
    val open get() = done == 0L
    val tagList: List<String> get() = tagsOf(tags)
    /** Whose answers it waits for (#29): several people, comma-separated in [waitFor]. */
    val people: List<String> get() = peopleOf(waitFor)
    /** Where or how it gets done (#26): several, comma-separated in [context]. */
    val contexts: List<String> get() = context.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val trip get() = kind == 1
    val dated get() = day > 0
    /**
     * The checklist's steps. A step may have its own day (#10: «составить» today, «подписать» on Monday, «получить ответ»
     * a day later), kept as «{epochDay}» right after the done flag: «0{20790}подписать».
     */
    val steps: List<Step> get() = checks.lines().filter { it.length > 1 }.map { l ->
        var rest = l.drop(1)
        val m = STEP_DAY.find(rest)
        if (m != null) rest = rest.substring(m.range.last + 1)
        // how long the step takes (#21), «<15>» after the day
        val n = STEP_MIN.find(rest)
        if (n != null) rest = rest.substring(n.range.last + 1)
        // the step's own due date (#40), «[epochDay]» after the minutes
        val by = STEP_BY.find(rest)
        if (by != null) rest = rest.substring(by.range.last + 1)
        Step(rest, l[0] == '1', m?.groupValues?.get(1)?.toLongOrNull() ?: 0, n?.groupValues?.get(1)?.toIntOrNull() ?: 0, by?.groupValues?.get(1)?.toLongOrNull() ?: 0)
    }
    /** The checklist as (text, ticked) pairs. */
    val items: List<Pair<String, Boolean>> get() = steps.map { it.text to it.done }
    /** New (text, ticked) pairs; each step keeps the day, the minutes and the due date it had (found by its text) unless [days] / [mins] / [bys] say otherwise. */
    fun withItems(l: List<Pair<String, Boolean>>, days: Map<String, Long> = steps.associate { it.text to it.day }, mins: Map<String, Int> = steps.associate { it.text to it.min },
                  bys: Map<String, Long> = steps.associate { it.text to it.by }) =
        copy(checks = l.filter { it.first.isNotBlank() }.joinToString("\n") { (if (it.second) "1" else "0") +
            (days[it.first]?.takeIf { d -> d > 0 }?.let { d -> "{$d}" } ?: "") + (mins[it.first]?.takeIf { m -> m > 0 }?.let { m -> "<$m>" } ?: "") +
            (bys[it.first]?.takeIf { d -> d > 0 }?.let { d -> "[$d]" } ?: "") + it.first })
    /** The last day a trip takes (a one-day thing ends on its day). */
    val lastDay get() = if (trip && until > day) until else day
}

/** One step of a task's checklist; [day] its own day, 0 none (#10); [min] how long it takes, 0 not said – a share of the task's time (#21). */
data class Step(val text: String, val done: Boolean, val day: Long = 0, val min: Int = 0, val by: Long = 0) // [by] its own due date, 0 none (#40)

private val STEP_DAY = Regex("^\\{(\\d+)\\}")
private val STEP_MIN = Regex("^<(\\d+)>")
private val STEP_BY = Regex("^\\[(\\d+)\\]")

/**
 * What was changed on a task's form ([edited] against what the form started from, [was]) put onto the task as it is now ([now]) (#22):
 * what changed elsewhere meanwhile – the frog of the day, the stage the stopwatch set, a step ticked on «Today» – stays.
 */
fun mergeEdits(was: Task, edited: Task, now: Task): Task {
    fun <T> pick(f: (Task) -> T): T = if (f(edited) != f(was)) f(edited) else f(now)
    return now.copy(title = pick { it.title }, note = pick { it.note }, folderId = pick { it.folderId }, inbox = pick { it.inbox }, day = pick { it.day },
        time = pick { it.time }, deadline = pick { it.deadline }, shelf = pick { it.shelf }, someday = pick { it.someday }, urgent = pick { it.urgent },
        important = pick { it.important }, stage = pick { it.stage }, context = pick { it.context }, estimate = pick { it.estimate }, waitFor = pick { it.waitFor },
        kind = pick { it.kind }, until = pick { it.until }, remind = pick { it.remind }, repeat = pick { it.repeat }, checks = pick { it.checks },
        done = pick { it.done }, doneDay = pick { it.doneDay }, frog = pick { it.frog }, dropped = pick { it.dropped }, tags = pick { it.tags }, off = pick { it.off },
        nudge = pick { it.nudge }, answered = pick { it.answered }, frogStep = pick { it.frogStep }, skips = pick { it.skips })
}

@Dao
interface Desk {
    @Query("SELECT * FROM Task ORDER BY `order`, id") fun tasks(): Flow<List<Task>>
    @Query("SELECT * FROM Task ORDER BY `order`, id") suspend fun taskList(): List<Task>
    @Query("SELECT * FROM Task WHERE id = :id") suspend fun task(id: Long): Task?
    @Query("SELECT * FROM Folder ORDER BY `order`, id") fun folders(): Flow<List<Folder>>
    @Query("SELECT * FROM Folder ORDER BY `order`, id") suspend fun folderList(): List<Folder>

    @Insert suspend fun insert(t: Task): Long
    @Update suspend fun update(t: Task)
    @Insert suspend fun insert(f: Folder): Long
    @Update suspend fun update(f: Folder)

    @Query("DELETE FROM Task WHERE id = :id") suspend fun deleteTask(id: Long)
    @Query("DELETE FROM Folder WHERE id = :id") suspend fun deleteFolder(id: Long)
    @Query("UPDATE Task SET folderId = 0 WHERE folderId = :id") suspend fun unfile(id: Long)

    @Query("DELETE FROM Task") suspend fun clearTasks()
    @Query("DELETE FROM Folder") suspend fun clearFolders()
    @Insert suspend fun insertTasks(l: List<Task>)
    @Insert suspend fun insertFolders(l: List<Folder>)

    @Query("SELECT * FROM Spent ORDER BY start") fun spents(): Flow<List<Spent>>
    @Query("SELECT * FROM Spent ORDER BY start") suspend fun spentList(): List<Spent>
    @Query("SELECT * FROM Spent WHERE `end` = 0 LIMIT 1") suspend fun running(): Spent?
    @Insert suspend fun insert(s: Spent): Long
    @Update suspend fun update(s: Spent)
    @Query("DELETE FROM Spent WHERE id = :id") suspend fun deleteSpent(id: Long)
    @Query("UPDATE Spent SET taskId = 0 WHERE taskId = :id") suspend fun untask(id: Long)
    @Query("UPDATE Spent SET folderId = 0 WHERE folderId = :id") suspend fun unfileSpent(id: Long)
    @Query("DELETE FROM Spent") suspend fun clearSpents()
    @Insert suspend fun insertSpents(l: List<Spent>)

    @Query("SELECT * FROM Memo ORDER BY at DESC") fun memos(): Flow<List<Memo>>
    @Query("SELECT * FROM Memo ORDER BY at DESC") suspend fun memoList(): List<Memo>
    @Insert suspend fun insert(m: Memo): Long
    @Update suspend fun update(m: Memo)
    @Query("DELETE FROM Memo WHERE id = :id") suspend fun deleteMemo(id: Long)
    @Query("UPDATE Memo SET taskId = 0 WHERE taskId = :id") suspend fun unpinMemos(id: Long)
    @Query("UPDATE Memo SET folderId = 0 WHERE folderId = :id") suspend fun unfileMemos(id: Long)
    @Query("DELETE FROM Memo") suspend fun clearMemos()
    @Insert suspend fun insertMemos(l: List<Memo>)
}

@Database(entities = [Task::class, Folder::class, Spent::class, Memo::class], version = 6, exportSchema = true)
abstract class Db : RoomDatabase() {
    abstract fun dao(): Desk

    companion object {
        /** 2: the time sheet (Spent) and a client's hourly rate. */
        private val M1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Spent` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `taskId` INTEGER NOT NULL, `folderId` INTEGER NOT NULL, `phase` TEXT NOT NULL, `note` TEXT NOT NULL, `start` INTEGER NOT NULL, `end` INTEGER NOT NULL)")
                db.execSQL("ALTER TABLE `Folder` ADD COLUMN `rate` INTEGER NOT NULL DEFAULT 0")
            }
        }
        /** 3: a folder's tags. */
        private val M2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `Folder` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
            }
        }
        /** 4: a task's own tags. */
        private val M3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `Task` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
            }
        }
        /** 5: notes that are not tasks (#42), tasks off the clock (#34). */
        private val M4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `Task` ADD COLUMN `off` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Memo` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `folderId` INTEGER NOT NULL, `taskId` INTEGER NOT NULL, `text` TEXT NOT NULL, `at` INTEGER NOT NULL)")
            }
        }
        /** 6: a date to ask about an answer and the answer itself (#52), a step as the hardest thing of the day (#47), repeats called off (#48). */
        private val M5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `Task` ADD COLUMN `nudge` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `Task` ADD COLUMN `answered` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `Task` ADD COLUMN `frogStep` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `Task` ADD COLUMN `skips` TEXT NOT NULL DEFAULT ''")
            }
        }
        fun create(ctx: Context) = Room.databaseBuilder(ctx, Db::class.java, "deskling.db").addMigrations(M1_2, M2_3, M3_4, M4_5, M5_6).build()
    }
}
