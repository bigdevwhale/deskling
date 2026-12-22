package app.deskling.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream

class BadBackup(val newer: Boolean = false) : Exception()

/** Everything in one JSON file: the tasks, the folders, the settings. */
data class Backup(val tasks: List<Task>, val folders: List<Folder>, val settings: Settings, val spents: List<Spent> = emptyList(), val memos: List<Memo> = emptyList()) {
    companion object {
        const val VERSION = 1

        fun write(@Suppress("UNUSED_PARAMETER") ctx: Context, out: OutputStream, b: Backup) {
            val j = JSONObject().put("app", "deskling").put("v", VERSION)
                .put("tasks", JSONArray(b.tasks.map { task(it) })).put("folders", JSONArray(b.folders.map { folder(it) })).put("settings", b.settings.json())
                .put("memos", JSONArray(b.memos.map { JSONObject().put("id", it.id).put("folder", it.folderId).put("task", it.taskId).put("text", it.text).put("at", it.at) }))
                .put("spent", JSONArray(b.spents.map { JSONObject().put("id", it.id).put("task", it.taskId).put("folder", it.folderId).put("phase", it.phase).put("note", it.note).put("start", it.start).put("end", it.end) }))
            out.write(j.toString().toByteArray(Charsets.UTF_8))
        }

        fun read(input: InputStream): Backup {
            val j = runCatching { JSONObject(input.readBytes().toString(Charsets.UTF_8)) }.getOrNull() ?: throw BadBackup()
            if (j.optString("app") != "deskling") throw BadBackup()
            if (j.optInt("v") > VERSION) throw BadBackup(newer = true)
            return runCatching {
                val t = j.getJSONArray("tasks"); val f = j.getJSONArray("folders")
                Backup((0 until t.length()).map { task(t.getJSONObject(it)) }, (0 until f.length()).map { folder(f.getJSONObject(it)) }, Settings.of(j.getJSONObject("settings")),
                    j.optJSONArray("spent")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { o -> Spent(o.getLong("id"), o.optLong("task"), o.optLong("folder"), o.optString("phase"), o.optString("note"), o.getLong("start"), o.optLong("end")) } } ?: emptyList(),
                    j.optJSONArray("memos")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { o -> Memo(o.getLong("id"), o.optLong("folder"), o.optLong("task"), o.optString("text"), o.optLong("at")) } } ?: emptyList())
            }.getOrElse { throw BadBackup() }
        }

        private fun task(t: Task) = JSONObject().put("id", t.id).put("title", t.title).put("note", t.note).put("folder", t.folderId).put("created", t.created)
            .put("inbox", t.inbox).put("day", t.day).put("time", t.time).put("deadline", t.deadline).put("shelf", t.shelf).put("someday", t.someday)
            .put("urgent", t.urgent).put("important", t.important).put("stage", t.stage).put("context", t.context).put("estimate", t.estimate)
            .put("waitFor", t.waitFor).put("kind", t.kind).put("until", t.until).put("remind", t.remind).put("repeat", t.repeat).put("checks", t.checks)
            .put("done", t.done).put("doneDay", t.doneDay).put("frog", t.frog).put("dropped", t.dropped).put("order", t.order).put("tags", t.tags).put("off", t.off)
            .put("nudge", t.nudge).put("answered", t.answered).put("frogStep", t.frogStep).put("skips", t.skips)
        private fun task(j: JSONObject) = Task(j.getLong("id"), j.getString("title"), j.optString("note"), j.optLong("folder"), j.optLong("created"),
            j.optBoolean("inbox"), j.optLong("day"), j.optInt("time", -1), j.optLong("deadline"), j.optLong("shelf"), j.optBoolean("someday"),
            j.optBoolean("urgent"), j.optBoolean("important"), j.optInt("stage"), j.optString("context"), j.optInt("estimate"), j.optString("waitFor"),
            j.optInt("kind"), j.optLong("until"), j.optLong("remind"), j.optString("repeat"), j.optString("checks"), j.optLong("done"), j.optLong("doneDay"),
            j.optLong("frog"), j.optBoolean("dropped"), j.optInt("order"), j.optString("tags"), j.optBoolean("off"),
            j.optLong("nudge"), j.optLong("answered"), j.optString("frogStep"), j.optString("skips"))
        private fun folder(f: Folder) = JSONObject().put("id", f.id).put("title", f.title).put("species", f.species).put("name", f.name).put("color", f.color)
            .put("since", f.since).put("order", f.order).put("closed", f.closed).put("shiny", f.shiny).put("note", f.note).put("rate", f.rate).put("tags", f.tags)
        private fun folder(j: JSONObject) = Folder(j.getLong("id"), j.getString("title"), j.getString("species"), j.optString("name"), j.optLong("color"),
            j.optLong("since"), j.optInt("order"), j.optLong("closed"), j.optBoolean("shiny"), j.optString("note"), j.optInt("rate"), j.optString("tags"))
    }
}
