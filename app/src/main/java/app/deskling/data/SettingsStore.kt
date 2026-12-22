package app.deskling.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** A fixed thing in the week the Табель takes out before tasks: the gym on Tuesdays 19–20:30, a class. [days] are ISO weekdays 1..7. */
data class Block(val title: String, val from: Int, val to: Int, val days: Set<Int>) {
    val minutes get() = ((to - from + 1440) % 1440).coerceAtLeast(0)
    fun json(): JSONObject = JSONObject().put("t", title).put("f", from).put("to", to).put("d", JSONArray(days.toList()))
    companion object { fun of(j: JSONObject) = Block(j.optString("t"), j.optInt("f"), j.optInt("to"), j.optJSONArray("d")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet()) }
}

/**
 * The day as the Clockmaker sees it: what is taken before any task. Times are minutes after midnight.
 * [open]/[close] are office hours: the briefing comes at [open], the Watchman locks up at [close].
 */
data class Routine(
    val wake: Int = 7 * 60,
    val sleep: Int = 23 * 60,
    val meals: Int = 90,
    val road: Int = 60,          // on workdays only
    val rest: Int = 90,
    val chores: Int = 45,
    val workdays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val open: Int = 9 * 60,
    val close: Int = 18 * 60,
    val blocks: List<Block> = emptyList(),
    val calendar: Boolean = false, // also take the phone calendar's events out
    val guess: Int = 30,         // what a task without an estimate is taken to need
    val set: Boolean = false,    // the user has looked at it at least once
    val on: Set<Long> = emptySet(),  // dates worked outside the usual week (a shift, a Saturday) (#15)
    val off: Set<Long> = emptySet(), // usual workdays not worked (a day off, a holiday) (#15)
    val shift: String = "",          // a shift cycle instead of the week (#23): one letter a day – d day shift, n night shift, s sleeping off, - day off
    val shiftFrom: Long = 0,         // the day the cycle's first letter falls on
    val shiftSince: Long = 0,        // the day the cycle was taken up: the days before keep the usual week, so the record stays as it was
) {
    /** The shift on [day] by the cycle: 'd', 'n', 's', '-'; null with no cycle. */
    fun shiftOn(day: Long): Char? = if (shift.isEmpty() || day < shiftSince) null else shift[Math.floorMod(day - shiftFrom, shift.length.toLong()).toInt()]
    /** Whether [day] is worked by the usual week or the shift cycle, before any date marked by hand. */
    fun usual(day: Long): Boolean = shiftOn(day)?.let { it == 'd' || it == 'n' } ?: (java.time.LocalDate.ofEpochDay(day).dayOfWeek.value in workdays)
    /** Whether [day] (epoch day) is worked: the usual week (or the shifts), then the dates marked by hand. */
    fun works(day: Long): Boolean = day in on || (day !in off && usual(day))
    /** [day] marked worked or not; a mark that only repeats the usual week is dropped, and old ones are let go. */
    fun mark(day: Long, work: Boolean): Routine {
        val usual = usual(day)
        val keep = { d: Long -> d >= day - 400 }
        return copy(on = (if (work && !usual) on + day else on - day).filter(keep).toSet(), off = (if (!work && usual) off + day else off - day).filter(keep).toSet())
    }

    fun json(): JSONObject = JSONObject().put("wake", wake).put("sleep", sleep).put("meals", meals).put("road", road).put("rest", rest).put("chores", chores)
        .put("workdays", JSONArray(workdays.toList())).put("open", open).put("close", close).put("blocks", JSONArray(blocks.map { it.json() }))
        .put("calendar", calendar).put("guess", guess).put("set", set).put("on", JSONArray(on.toList())).put("off", JSONArray(off.toList()))
        .put("shift", shift).put("shiftFrom", shiftFrom).put("shiftSince", shiftSince)
    companion object {
        private fun days(a: JSONArray?): Set<Long> = a?.let { (0 until it.length()).map { i -> it.getLong(i) }.toSet() } ?: emptySet()
        fun of(j: JSONObject?): Routine {
            if (j == null) return Routine()
            val d = Routine()
            return Routine(j.optInt("wake", d.wake), j.optInt("sleep", d.sleep), j.optInt("meals", d.meals), j.optInt("road", d.road), j.optInt("rest", d.rest),
                j.optInt("chores", d.chores), j.optJSONArray("workdays")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: d.workdays,
                j.optInt("open", d.open), j.optInt("close", d.close), j.optJSONArray("blocks")?.let { a -> (0 until a.length()).map { Block.of(a.getJSONObject(it)) } } ?: emptyList(),
                j.optBoolean("calendar"), j.optInt("guess", d.guess), j.optBoolean("set"), days(j.optJSONArray("on")), days(j.optJSONArray("off")),
                j.optString("shift").filter { it in "dns-" }, j.optLong("shiftFrom"), j.optLong("shiftSince"))
        }
    }
}

/** A ready list of steps («Публикация поста»: текст, картинка, хэштеги…) to put into a task in one tap. */
data class Checklist(val name: String, val items: List<String>) {
    fun json(): JSONObject = JSONObject().put("n", name).put("i", JSONArray(items))
    companion object { fun of(j: JSONObject) = Checklist(j.optString("n"), j.optJSONArray("i")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()) }
}

/** Everything that isn't a task or a folder. */
data class Settings(
    val onboarded: Boolean = false,
    val fem: Boolean = false,                    // «сделала» rather than «сделал»
    val theme: String = "system",
    val seen: Set<String> = emptySet(),          // introductions read
    val spent: Int = 0,                          // paperclips spent in the shop
    val bonus: Int = 0,                          // paperclips from quests claimed
    val claimed: Set<String> = emptySet(),       // "d:<day>:<quest>", "w:<week>:<quest>", chests "d:<day>:chest"
    val items: Set<String> = emptySet(),         // decorations bought
    val ranks: Map<String, Int> = emptyMap(),    // the rank last celebrated, per staff key ("post:courier", "folder:12")
    val stamps: Set<String> = emptySet(),        // stamps already celebrated
    val names: Map<String, String> = emptyMap(), // the posts' names given by the user
    val shiny: Set<String> = emptySet(),         // posts recoloured with the shine ink
    val routine: Routine = Routine(),
    val briefs: Set<Long> = emptySet(),          // days a morning briefing was held
    val reviews: Set<Long> = emptySet(),         // Mondays of the weeks a Friday review was held
    val contexts: List<String> = emptyList(),    // own contexts besides the four standard ones
    val digest: Boolean = true,                  // the morning list at office opening
    val closing: Boolean = true,                 // the Watchman's word at closing time
    val sent: Map<String, Long> = emptyMap(),    // the day each daily note was last sent
    val returned: Set<Long> = emptySet(),        // shelved tasks already brought back (ids)
    val money: String = "",                      // the currency sign for client rates, "" = the language's
    val lists: List<Checklist> = emptyList(),    // ready lists of steps
    val folderLists: Map<String, String> = emptyMap(), // folder id → the ready list its new tasks start with
    val lamp: Boolean = true,                    // the green lamp on the desk is lit (#20)
    val stepFrogs: Set<Long> = emptySet(),       // days the hardest thing was a step, and it was done (#47)
) {
    fun list(name: String) = lists.firstOrNull { it.name.equals(name, true) }
    fun json(): JSONObject = JSONObject().apply {
        put("onboarded", onboarded); put("fem", fem); put("theme", theme); put("seen", JSONArray(seen.toList()))
        put("spent", spent); put("bonus", bonus); put("claimed", JSONArray(claimed.toList())); put("items", JSONArray(items.toList()))
        put("ranks", JSONObject().apply { ranks.forEach { (k, v) -> put(k, v) } }); put("stamps", JSONArray(stamps.toList()))
        put("names", JSONObject().apply { names.forEach { (k, v) -> put(k, v) } }); put("shiny", JSONArray(shiny.toList()))
        put("routine", routine.json()); put("briefs", JSONArray(briefs.toList())); put("reviews", JSONArray(reviews.toList()))
        put("contexts", JSONArray(contexts)); put("digest", digest); put("closing", closing)
        put("sent", JSONObject().apply { sent.forEach { (k, v) -> put(k, v) } }); put("returned", JSONArray(returned.toList())); put("money", money)
        put("lists", JSONArray(lists.map { it.json() })); put("folderLists", JSONObject().apply { folderLists.forEach { (k, v) -> put(k, v) } }); put("lamp", lamp); put("stepFrogs", JSONArray(stepFrogs.toList()))
    }

    companion object {
        fun of(j: JSONObject): Settings {
            fun list(k: String) = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            fun longs(k: String) = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getLong(it) } }?.toSet() ?: emptySet()
            fun ints(k: String) = j.optJSONObject(k)?.let { o -> o.keys().asSequence().associateWith { o.getInt(it) } } ?: emptyMap()
            fun strs(k: String) = j.optJSONObject(k)?.let { o -> o.keys().asSequence().associateWith { o.getString(it) } } ?: emptyMap()
            return Settings(j.optBoolean("onboarded"), j.optBoolean("fem"), j.optString("theme", "system"), list("seen").toSet(),
                j.optInt("spent"), j.optInt("bonus"), list("claimed").toSet(), list("items").toSet(), ints("ranks"), list("stamps").toSet(),
                strs("names"), list("shiny").toSet(), Routine.of(j.optJSONObject("routine")), longs("briefs"), longs("reviews"), list("contexts"),
                j.optBoolean("digest", true), j.optBoolean("closing", true),
                j.optJSONObject("sent")?.let { o -> o.keys().asSequence().associateWith { o.getLong(it) } } ?: emptyMap(), longs("returned"), j.optString("money"),
                j.optJSONArray("lists")?.let { a -> (0 until a.length()).map { Checklist.of(a.getJSONObject(it)) } } ?: emptyList(), strs("folderLists"), j.optBoolean("lamp", true), longs("stepFrogs"))
        }
    }
}

private val Context.store by preferencesDataStore("deskling")
private val KEY = stringPreferencesKey("settings")

class SettingsStore(private val ctx: Context) {
    val settings: Flow<Settings> = ctx.store.data.map { p -> p[KEY]?.let { runCatching { Settings.of(JSONObject(it)) }.getOrNull() } ?: Settings() }
    suspend fun now(): Settings = settings.first()
    suspend fun update(f: (Settings) -> Settings) { ctx.store.edit { p ->
        val cur = p[KEY]?.let { runCatching { Settings.of(JSONObject(it)) }.getOrNull() } ?: Settings()
        p[KEY] = f(cur).json().toString() } }
}
