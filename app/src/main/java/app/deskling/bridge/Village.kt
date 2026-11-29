package app.deskling.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import app.deskling.AppContainer
import app.deskling.BuildConfig
import app.deskling.DeskApp
import app.deskling.data.BadBackup
import app.deskling.data.Backup
import app.deskling.domain.Book
import app.deskling.domain.Lang
import app.deskling.domain.Staff
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/**
 * The bridge to Lingvale, the village where the pets of all the -ling apps live together.
 *
 * Lingvale asks through ContentResolver.call() and nobody else gets an answer: the caller must be Lingvale signed
 * with its release key (a debug or demo build also answers a Lingvale built with the same debug key).
 * Protocol v2, the same in every -ling app:
 *  - "hello"    → {v}
 *  - "snapshot" → {json}: pets, species, days of activity, the last week's events
 *  - "art"      → {bytes}: one picture from res/drawable-nodpi (pet_*, egg_*, decor_*, stamp_*, *_bg)
 *  - "backup"   (extras {fd}: a file open for writing) → {ok, name}: writes the same backup file the settings save
 *  - "restore"  (extras {fd}: a file open for reading) → {ok, error}: loads such a file, as the settings' «Restore» does,
 *    replacing what is on the phone; error is "newer" (a file from a newer version), "busy" or "bad"
 * Only "restore" changes anything here, and Lingvale asks the player before it calls it.
 */
class VillageProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        if (!trusted(ctx)) throw SecurityException("Only Lingvale may ask")
        return when (method) {
            "hello" -> Bundle().apply { putInt("v", VERSION) }
            "snapshot" -> Bundle().apply { putString("json", runBlocking { snapshot(container(ctx)) }.toString()) }
            "art" -> art(ctx, arg)
            "backup" -> backup(ctx, extras)
            "restore" -> restore(ctx, extras)
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun fd(extras: Bundle?): ParcelFileDescriptor? = extras?.getParcelable("fd")

    private fun backup(ctx: Context, extras: Bundle?): Bundle {
        val fd = fd(extras) ?: return Bundle().apply { putBoolean("ok", false) }
        val ok = runCatching {
            val b = runBlocking { container(ctx).backup() }
            ParcelFileDescriptor.AutoCloseOutputStream(fd).use { Backup.write(ctx, it, b) }
        }.onFailure { runCatching { fd.close() } }.isSuccess
        return Bundle().apply { putBoolean("ok", ok); putString("name", "deskling.json") }
    }

    private fun restore(ctx: Context, extras: Bundle?): Bundle {
        val fd = fd(extras) ?: return Bundle().apply { putBoolean("ok", false); putString("error", "bad") }
        val error = try {
            val b = ParcelFileDescriptor.AutoCloseInputStream(fd).use { Backup.read(it) }
            runBlocking { container(ctx).restore(b) }
            null
        } catch (e: BadBackup) {
            if (e.newer) "newer" else "bad"
        } catch (e: Exception) {
            runCatching { fd.close() }; "bad"
        }
        return Bundle().apply { putBoolean("ok", error == null); if (error != null) putString("error", error) }
    }

    private fun trusted(ctx: Context): Boolean {
        val pkg = callingPackage ?: return false
        if (pkg != HUB && !pkg.startsWith("$HUB.")) return false
        val pm = ctx.packageManager
        if (HUB_CERTS.any { pm.hasSigningCertificate(pkg, it, PackageManager.CERT_INPUT_SHA256) }) return true
        return BuildConfig.DEBUG && pm.checkSignatures(pkg, ctx.packageName) == PackageManager.SIGNATURE_MATCH
    }

    private fun art(ctx: Context, name: String?): Bundle? {
        if (name == null || !ART.matches(name)) return null
        // Lingvale asks for egg_<species>; here the eggs are twelve patterns shared by the staff
        val file = if (name.startsWith("egg_") && name.drop(4).toIntOrNull() == null) app.deskling.ui.art.eggOf(name.drop(4)) else name
        @Suppress("DiscouragedApi")
        val id = ctx.resources.getIdentifier(file, "drawable", ctx.packageName)
        if (id == 0) return null
        return Bundle().apply { putByteArray("bytes", ctx.resources.openRawResource(id).use { it.readBytes() }) }
    }

    /** The provider can be asked before the application has finished starting; wait for it a little. */
    private fun container(ctx: Context): AppContainer {
        repeat(100) {
            runCatching { return (ctx.applicationContext as DeskApp).container }
            Thread.sleep(30)
        }
        error("not ready")
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        const val VERSION = 2
        const val HUB = "app.lingvale"
        /** SHA-256 of Lingvale's certificates: our release key (GitHub) and the key Google Play signs it with. */
        private val HUB_CERTS = listOf(
            hex("CEF40A1786896D829CFA53115693AC9A53FC0349EAB84BAF64EFA648592D1ABF"),
            hex("6C264B7D86407B8DD761F54A065D5EE47815209358E9A7D448737E0AE1535752"),
        )
        private val ART = Regex("""(pet|egg|decor|stamp|prop)_[a-z0-9_]+|[a-z]+_bg""")
        private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        private fun color(c: Long) = "#%06X".format(c and 0xFFFFFF)

        /** The village counts 0 egg, 1 baby, 2 youngster, 3 grown, 4 master; here −1 egg … 7 director. */
        fun villageStage(stage: Int) = when { stage < 0 -> 0; stage == 0 -> 1; stage <= 2 -> 2; stage <= 4 -> 3; else -> 4 }

        /** Everything Lingvale shows of the office: the staff (ranks as growth), the days of work done, the last week. */
        suspend fun snapshot(c: AppContainer): JSONObject {
            val now = LocalTime.now()
            val b = Book(c.dao.taskList(), c.dao.folderList(), c.settings.now(), LocalDate.now().toEpochDay(), now.hour * 60 + now.minute)
            val petsJson = JSONArray()
            val stage = b.onStage
            b.staff.filter { it.hatched || it.post }.forEachIndexed { i, m ->
                petsJson.put(JSONObject()
                    .put("id", i + 1).put("species", m.kind.id).put("name", m.name)
                    .put("stage", villageStage(m.stage)).put("progress", m.progress.toDouble())
                    .put("slot", stage.take(3).indexOfFirst { it.key == m.key }).put("shiny", m.shiny)
                    .put("found", (m.folder?.since ?: b.firstDay) * 86400_000L).put("hatched", b.firstDay * 86400_000L))
            }
            val speciesJson = JSONArray()
            Staff.all.forEach { k ->
                speciesJson.put(JSONObject().put("id", k.id).put("ru", k.ru).put("en", k.en).put("color", color(k.color))
                    .put("aboutRu", k.aboutRu.replace("{|а}", "")).put("aboutEn", k.aboutEn).put("rare", false))
            }
            val daysJson = JSONArray()
            b.doneByDay.toSortedMap().forEach { (d, l) ->
                if (d > b.today - 400) daysJson.put(JSONObject().put("d", d).put("n", l.size).put("min", l.sumOf { b.est(it) }))
            }
            val eventsJson = JSONArray()
            b.done.filter { it.doneDay > b.today - 8 }.forEach { t ->
                val f = b.folderOf(t)
                eventsJson.put(JSONObject().put("at", t.done).put("min", b.est(t))
                    .put("ru", (f?.let { "${it.name}: " } ?: "") + t.title).put("en", (f?.let { "${it.name}: " } ?: "") + t.title))
            }
            return JSONObject()
                .put("v", VERSION).put("app", "deskling").put("version", BuildConfig.VERSION_NAME)
                .put("ru", Lang.ru).put("scene", "room_bg")
                .put("pets", petsJson).put("species", speciesJson).put("days", daysJson).put("events", eventsJson)
        }
    }
}
