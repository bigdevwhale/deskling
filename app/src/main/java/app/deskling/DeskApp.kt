package app.deskling

import android.app.Application
import android.content.Context
import androidx.room.withTransaction
import app.deskling.data.Backup
import app.deskling.data.Checklist
import app.deskling.data.Db
import app.deskling.data.Folder
import app.deskling.data.SettingsStore
import app.deskling.data.Spent
import app.deskling.data.Task
import app.deskling.data.tagsOf
import app.deskling.domain.fmtDayShort
import app.deskling.domain.Moves
import app.deskling.domain.Book
import app.deskling.domain.Decors
import app.deskling.domain.Draft
import app.deskling.domain.Lang
import app.deskling.domain.Parse
import app.deskling.domain.Say
import app.deskling.domain.Staff
import app.deskling.domain.Tray
import app.deskling.domain.dayOf
import app.deskling.domain.minsShort
import app.deskling.domain.today
import app.deskling.domain.weekStart
import app.deskling.domain.tr
import app.deskling.notify.Alarms
import app.deskling.notify.Timer
import app.deskling.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.deskling.domain.Repeat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/** A word at the top of the screen; with [undo], an «Отменить» button next to it (#7, #22). */
class Note(val text: String, val undo: (suspend AppContainer.() -> Unit)? = null)

class AppContainer(context: Context) {
    val app: Context = context.applicationContext
    val db = Db.create(app)
    val dao = db.dao()
    val settings = SettingsStore(app)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val news = MutableSharedFlow<Note>(extraBufferCapacity = 8)
    private val lock = Mutex()
    /** The day the office lives by; the demo moves it while seeding. */
    @Volatile var clock: () -> Long = { today() }
    @Volatile var minute: () -> Int = { LocalTime.now().let { it.hour * 60 + it.minute } }
    /** The moment «now» in ms (the demo's seed sets it into the past). */
    @Volatile var nowMs: () -> Long = { System.currentTimeMillis() }

    fun write(block: suspend AppContainer.() -> Unit) { scope.launch { block() } }
    fun say(s: String) { news.tryEmit(Note(s)) }
    /** A word that can be taken back: [undo] runs on «Отменить». */
    fun say(s: String, undo: suspend AppContainer.() -> Unit) { news.tryEmit(Note(s, undo)) }

    suspend fun book(): Book = Book(dao.taskList(), dao.folderList(), settings.now(), clock(), minute(), spents = dao.spentList(), nowMs = nowMs())

    // ---------- tasks ----------

    /** One line from the capture field: understood by the Secretary and filed. A line with no date goes to the inbox. */
    suspend fun capture(line: String, inboxOnly: Boolean = false): Task? {
        if (line.isBlank()) return null
        val d = Parse.read(line, clock(), minute())
        return saveTask(fromDraft(d, inboxOnly))
    }

    suspend fun fromDraft(d: Draft, inboxOnly: Boolean = false): Task {
        val asTag = d.folder.isNotBlank() && isTagNotFolder(d.folder)
        val folder = if (d.folder.isBlank() || asTag) 0L else folderFor(d.folder)
        val tags = tagsOf((d.tags + if (asTag) listOf(d.folder) else emptyList()).joinToString(",")).joinToString(", ")
        val sorted = !inboxOnly && (d.day > 0 || d.deadline > 0 || d.shelf > 0 || d.someday || d.waitFor.isNotBlank())
        return Task(title = d.title.ifBlank { tr("Без названия", "Untitled") }, folderId = folder, created = nowMs(), inbox = !sorted,
            day = d.day, time = d.time, deadline = d.deadline, shelf = d.shelf, someday = d.someday, urgent = d.urgent, important = d.important,
            context = d.context, estimate = d.estimate, waitFor = d.waitFor, kind = if (d.trip) 1 else 0, until = d.until, repeat = d.repeat,
            remind = if (d.time >= 0 && d.day > 0) at(d.day, d.time) else if (d.remind && d.day > 0) at(d.day, settings.now().routine.open) else 0, tags = tags)
    }

    /** «#клиенты» when there's no such folder but there is such a tag: the tag is meant, not a new folder. */
    suspend fun isTagNotFolder(word: String): Boolean {
        val fs = dao.folderList().filter { it.closed == 0L }
        if (fs.any { it.title.contains(word, true) }) return false
        return (fs.flatMap { it.tagList } + dao.taskList().flatMap { it.tagList }).any { it.equals(word, true) }
    }

    /** A folder by a tag word: the first whose title starts with it, or a new one with a fresh clerk. */
    private suspend fun folderFor(tag: String): Long {
        val l = dao.folderList()
        l.firstOrNull { it.closed == 0L && it.title.equals(tag, true) }?.let { return it.id }
        l.firstOrNull { it.closed == 0L && it.title.startsWith(tag, true) }?.let { return it.id }
        // «#Северный» finds «Клиент «Северный»»: a word inside the title will do
        l.firstOrNull { it.closed == 0L && it.title.contains(tag, true) }?.let { return it.id }
        val used = l.filter { it.closed == 0L }.map { it.species }.toSet()
        val k = Staff.clerks.firstOrNull { it.id !in used } ?: Staff.clerks.random()
        return saveFolder(Folder(title = tag.replaceFirstChar { it.uppercase() }, species = k.id, name = k.defaultName,
            color = Staff.colors[l.size % Staff.colors.size], since = clock()))
    }

    fun at(day: Long, min: Int): Long = LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + min * 60_000L

    suspend fun saveTask(t: Task): Task = lock.withLock {
        var fixed = t.copy(until = if (t.trip && t.until < t.day) t.day else t.until)
        // a new task in a folder with a ready list starts with its steps
        if (t.id == 0L && t.checks.isEmpty() && t.folderId > 0) settings.now().let { s -> s.folderLists[t.folderId.toString()]?.let { s.list(it) } }
            ?.let { l -> fixed = fixed.withItems(l.items.map { it to false }) }
        // a step named the hardest of the day, ticked or unticked (#47): the day is noted, as a step keeps no date of its doing
        val was = if (t.id == 0L) null else dao.task(t.id)
        if (was != null && was.frogStep == fixed.frogStep && was.frog == fixed.frog && fixed.frog == clock() && was.stepFrogEaten != fixed.stepFrogEaten)
            settings.update { it.copy(stepFrogs = if (fixed.stepFrogEaten) it.stepFrogs + fixed.frog else it.stepFrogs - fixed.frog) }
        val id = if (t.id == 0L) dao.insert(fixed.copy(order = (dao.taskList().maxOfOrNull { it.order } ?: 0) + 1)) else { dao.update(fixed); t.id }
        val out = fixed.copy(id = id)
        Alarms.sync(app, out)
        Widgets.refresh(app)
        out
    }

    /** Done: stamped, and a repeating task puts its next copy on the desk. [day] – done on an earlier day, forgot to tick it then (#12). */
    suspend fun complete(t: Task, day: Long? = null): Task? {
        val now = nowMs()
        // done stops the stopwatch running on it
        if (dao.running()?.taskId == t.id) stopTimer()
        val (at, d) = stampFor(day ?: dayOf(now))
        saveTask(t.copy(done = at, doneDay = d, stage = 2, inbox = false))
        return next(t, settings.now().routine::works)?.let { saveTask(it) }
    }
    /** Done, said with [msg] and an «Отменить» that puts it back as it was – and takes away the next copy of a repeating one (#7, #22). */
    suspend fun done(t: Task, msg: String, day: Long? = null) {
        val next = complete(t, day)
        say(msg) { saveTask(t); next?.let { deleteTask(it) }; say(tr("Вернула в работу: ", "Back in work: ") + t.title) }
    }
    /** Ticks one step of a task's checklist (#10, from «Today»). */
    suspend fun tickStep(t: Task, text: String) = saveTask(t.withItems(t.items.map { if (it.first == text) it.first to true else it }))
    /** Ticks or unticks a step right from the list (#39). */
    suspend fun toggleStep(t: Task, text: String) = saveTask(t.withItems(t.items.map { if (it.first == text) it.first to !it.second else it }))
    /** A done task moved to the day it was really done (#12). */
    suspend fun doneOn(t: Task, day: Long) { val (at, d) = stampFor(day); saveTask(t.copy(done = at, doneDay = d)) }
    /** The stamp for a day: now for today, before closing time for a day gone by (so it counts as done in office hours). */
    private suspend fun stampFor(day: Long): Pair<Long, Long> {
        val now = nowMs()
        if (day >= dayOf(now)) return now to dayOf(now)
        val r = settings.now().routine
        return at(day, (r.close - 30).coerceAtLeast(r.open)) to day
    }
    suspend fun reopen(t: Task) = saveTask(t.copy(done = 0, doneDay = 0, stage = 1, dropped = false))
    suspend fun drop(t: Task) = saveTask(t.copy(dropped = true))
    suspend fun deleteTask(t: Task) = lock.withLock { dao.deleteTask(t.id); dao.untask(t.id); dao.unpinMemos(t.id); Alarms.cancel(app, t.id); Widgets.refresh(app) }

    private fun next(t: Task, works: (Long) -> Boolean): Task? = Moves.next(t, clock(), nowMs(), works = works)

    /** This time of a repeating task is called off (#48): the same task goes on to its next date, nothing is counted as done. */
    suspend fun skipOnce(t: Task) {
        val n = Moves.next(t, clock(), nowMs(), clock(), settings.now().routine::works) ?: return
        saveTask(n.copy(id = t.id, created = t.created, order = t.order))
        fun day(x: Task) = fmtDayShort(if (x.day > 0) x.day else x.deadline)
        say(tr("${day(t)} пропускаем, следующий раз – ${day(n)}", "${day(t)} skipped, next time ${day(n)}")) { saveTask(t) }
    }
    /** One date ahead of a repeating task called off (#48). */
    suspend fun skipDay(t: Task, day: Long) {
        saveTask(t.copy(skips = (t.skipped + day).sorted().joinToString(",")))
        say(tr("${fmtDayShort(day)} не будет: ", "Off on ${fmtDayShort(day)}: ") + t.title) { dao.task(t.id)?.let { saveTask(it.copy(skips = t.skips)) } }
    }

    /** Put off till [day], today's steps rather than the whole task if it has them (#51); says so if that is past the due date (#53). */
    suspend fun postpone(t: Task, day: Long, withDue: Boolean = false) {
        val r = saveTask(Moves.push(t, clock(), day, withDue))
        val late = r.deadline in 1 until day
        say((if (day == clock() + 1) tr("На завтра: ", "Tomorrow: ") else tr("На ${fmtDayShort(day)}: ", "To ${fmtDayShort(day)}: ")) + t.title +
            if (late) tr(" – позже срока (${fmtDayShort(r.deadline)})", " – past its due date (${fmtDayShort(r.deadline)})") else "") { saveTask(t) }
    }

    /** The answer waited for has come (#52). */
    suspend fun answer(t: Task) { saveTask(t.copy(answered = clock(), nudge = 0)); say(tr("Ответ получен: ", "Answered: ") + t.title) { saveTask(t) } }
    /** Not now: ask about the answer on [day]. */
    suspend fun askOn(t: Task, day: Long) = saveTask(t.copy(nudge = at(day, settings.now().routine.open)))

    suspend fun moveTo(t: Task, day: Long) = saveTask(t.copy(day = day, inbox = false, shelf = if (day > 0) 0 else t.shelf, someday = false,
        remind = if (t.time >= 0 && day > 0) at(day, t.time) else if (t.remind > 0 && t.day > 0 && day > 0) t.remind + (day - t.day) * 86_400_000L else t.remind))
    suspend fun toTray(t: Task, tray: Tray) = saveTask(t.copy(inbox = false, urgent = tray == Tray.HOT || tray == Tray.PASS, important = tray == Tray.HOT || tray == Tray.MAIN))
    suspend fun shelve(t: Task, day: Long) = saveTask(t.copy(shelf = day, day = 0, inbox = false, someday = false))
    suspend fun someday(t: Task) = saveTask(t.copy(someday = true, day = 0, inbox = false))
    suspend fun setStage(t: Task, stage: Int) = if (stage >= 2) complete(t) else { saveTask(t.copy(stage = stage, inbox = false)); Unit }

    /** One frog a day: naming another takes the mark off the first. [step] – one step of [t] rather than all of it (#47): the task keeps its day. */
    suspend fun setFrog(t: Task?, step: String = "") = lock.withLock {
        val d = clock()
        dao.taskList().filter { it.frog == d && it.open }.forEach { dao.update(it.copy(frog = 0, frogStep = "")) }
        if (t != null) dao.update(t.copy(frog = d, frogStep = step, day = if (step.isNotEmpty()) t.day else if (t.day == 0L || t.day > d) d else t.day, inbox = false))
        Widgets.refresh(app)
    }

    /** The Табель's «make it fit»: the moves Book.unload suggests. */
    suspend fun unload(moves: List<Pair<Task, Long>>) { moves.forEach { (t, d) -> moveTo(t, d) } }

    // ---------- folders ----------

    suspend fun saveFolder(f: Folder): Long = lock.withLock {
        if (f.id == 0L) dao.insert(f.copy(order = (dao.folderList().maxOfOrNull { it.order } ?: -1) + 1, shiny = false))
        else { dao.update(f); f.id }
    }
    // ---------- ready lists of steps ----------

    /** Saves the steps under [name]; a list of that name is replaced. */
    suspend fun saveList(name: String, items: List<String>) = settings.update { s ->
        val l = Checklist(name.trim(), items.map { it.trim() }.filter { it.isNotEmpty() })
        s.copy(lists = s.lists.filterNot { it.name.equals(l.name, true) } + l)
    }
    suspend fun deleteList(name: String) = settings.update { s ->
        s.copy(lists = s.lists.filterNot { it.name.equals(name, true) }, folderLists = s.folderLists.filterValues { !it.equals(name, true) })
    }
    /** The ready list a folder's new tasks start with; "" for none. */
    suspend fun setFolderList(folder: Long, name: String) = settings.update { s ->
        s.copy(folderLists = if (name.isEmpty()) s.folderLists - folder.toString() else s.folderLists + (folder.toString() to name))
    }

    suspend fun deleteFolder(f: Folder) = lock.withLock { dao.unfile(f.id); dao.unfileSpent(f.id); dao.unfileMemos(f.id); dao.deleteFolder(f.id) }

    /** A note that is not a task (#42): written, changed (blank text removes it). */
    suspend fun saveMemo(m: app.deskling.data.Memo) { if (m.text.isBlank()) { if (m.id != 0L) dao.deleteMemo(m.id) } else if (m.id == 0L) dao.insert(m.copy(text = m.text.trim())) else dao.update(m.copy(text = m.text.trim())) }
    suspend fun deleteMemo(m: app.deskling.data.Memo) = dao.deleteMemo(m.id)

    // ---------- the stopwatch ----------

    /**
     * Start counting time on [task] (its folder's client), or just for [folder]; a running timer is stopped first.
     * [phase] is the stage of the job; by default the last one used on that task.
     */
    suspend fun startTimer(task: Task?, folder: Long = task?.folderId ?: 0, phase: String? = null) {
        stopTimer(quiet = true)
        val ph = phase ?: task?.let { t -> dao.spentList().lastOrNull { it.taskId == t.id }?.phase } ?: ""
        val sp = Spent(taskId = task?.id ?: 0, folderId = folder, phase = ph, start = nowMs())
        val id = lock.withLock { dao.insert(sp) }
        Timer.show(app, sp.copy(id = id))
        // a task worked on is in work on the board
        if (task != null && task.open && task.stage == 0) saveTask(task.copy(stage = 1, inbox = false))
    }

    /** Stop the running timer; less than a minute isn't kept. Returns the minutes counted. */
    suspend fun stopTimer(quiet: Boolean = false): Int {
        val r = dao.running() ?: return 0
        val now = nowMs()
        val min = ((now - r.start) / 60_000L).toInt()
        lock.withLock { if (min < 1) dao.deleteSpent(r.id) else dao.update(r.copy(end = now)) }
        Timer.cancel(app)
        if (!quiet) say(if (min < 1) tr("Меньше минуты – не записываю", "Under a minute – not kept") else tr("Учтено: ", "Logged: ") + minsShort(min))
        return min
    }

    suspend fun saveSpent(s: Spent) = lock.withLock {
        val fixed = if (!s.running && s.end < s.start) s.copy(end = s.start) else s
        if (s.id == 0L) dao.insert(fixed) else { dao.update(fixed); s.id }
    }
    suspend fun deleteSpent(s: Spent) = lock.withLock { dao.deleteSpent(s.id); if (s.running) Timer.cancel(app) }

    // ---------- the briefing, the review ----------

    suspend fun briefed() = settings.update { it.copy(briefs = it.briefs + clock()) }
    suspend fun reviewed() = settings.update { it.copy(reviews = it.reviews + weekStart(clock())) }

    // ---------- quests, the shop ----------

    suspend fun claim(key: String, reward: Int) = settings.update { if (key in it.claimed) it else it.copy(claimed = it.claimed + key, bonus = it.bonus + reward) }

    suspend fun buy(id: String): Boolean = lock.withLock {
        val d = Decors.byId[id] ?: return@withLock false
        val b = book()
        if (id in b.s.items || b.clips < d.price || b.level < d.level) return@withLock false
        settings.update { it.copy(spent = it.spent + d.price, items = it.items + id) }
        true
    }
    /** Shine ink for a member of staff: a post's key or a folder's clerk. */
    suspend fun shine(key: String): Boolean = lock.withLock {
        val b = book()
        if (b.clips < Decors.SHINY) return@withLock false
        if (key.startsWith("post:")) settings.update { it.copy(spent = it.spent + Decors.SHINY, shiny = it.shiny + key.drop(5)) }
        else { val f = b.folderById[key.drop(7).toLongOrNull()] ?: return@withLock false
            // bought for a folder's clerk: kept apart from the old random shine (#36)
            settings.update { it.copy(spent = it.spent + Decors.SHINY, shiny = it.shiny + "folder:${f.id}") }; dao.update(f.copy(shiny = true)) }
        true
    }

    suspend fun told(rank: Pair<String, Int>? = null, stamps: Set<String>? = null) = settings.update {
        it.copy(ranks = if (rank != null) it.ranks + rank else it.ranks, stamps = if (stamps != null) it.stamps + stamps else it.stamps)
    }

    // ---------- a copy in a file ----------

    suspend fun backup(): Backup = lock.withLock { Backup(dao.taskList(), dao.folderList(), settings.now(), dao.spentList(), dao.memoList()) }

    /** Everything here gives way to what the file holds: all of it, or, if something fails, none of it. */
    suspend fun restore(b: Backup) = lock.withLock {
        db.withTransaction {
            dao.clearTasks(); dao.clearFolders(); dao.clearSpents(); dao.clearMemos()
            dao.insertFolders(b.folders); dao.insertTasks(b.tasks); dao.insertSpents(b.spents); dao.insertMemos(b.memos)
        }
        settings.update { b.settings }
        Say.fem = b.settings.fem
        Alarms.syncAll(app)
        Widgets.refresh(app)
    }
}

class DeskApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Lang.ru = resources.configuration.locales[0].language == "ru"
        container = AppContainer(this)
        container.scope.launch {
            Say.fem = container.settings.now().fem
            // #38: a task was made a trip just for the word in its title («Оформить командировку»). Once, such one-day
            // «trips» whose title doesn't begin with the word become ordinary tasks again (the trips ladder counted them)
            val c = container
            // #36: no more rare colours by chance – a clerk who got them at random is back in its own colours. Bought
            // and chance shine weren't told apart before, so each one taken off gives its ink's price back in paperclips
            if ("fix.shiny" !in c.settings.now().seen) {
                val lucky = c.dao.folderList().filter { it.shiny && "folder:${it.id}" !in c.settings.now().shiny }
                lucky.forEach { c.dao.update(it.copy(shiny = false)) }
                c.settings.update { it.copy(seen = it.seen + "fix.shiny", spent = (it.spent - lucky.size * app.deskling.domain.Decors.SHINY).coerceAtLeast(0)) }
            }
            if ("fix.trip" !in c.settings.now().seen) {
                c.dao.taskList().filter { it.trip && it.until <= it.day && !app.deskling.domain.Parse.isTrip(it.title) }.forEach { c.dao.update(it.copy(kind = 0, until = 0)) }
                c.settings.update { it.copy(seen = it.seen + "fix.trip") }
            }
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as DeskApp).container
