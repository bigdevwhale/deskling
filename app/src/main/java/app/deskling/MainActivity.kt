package app.deskling

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.deskling.data.DemoSeed
import app.deskling.data.Settings
import app.deskling.domain.Lang
import app.deskling.domain.Say
import app.deskling.domain.tr
import app.deskling.notify.Alarms
import app.deskling.notify.Daily
import app.deskling.ui.Onboarding
import app.deskling.ui.Root
import app.deskling.ui.Start
import app.deskling.ui.theme.DeskTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val askNotes = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEMO && BuildConfig.DEMO_LANG.isNotEmpty() && AppCompatDelegate.getApplicationLocales().toLanguageTags() != BuildConfig.DEMO_LANG) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(BuildConfig.DEMO_LANG)); return }
        Lang.ru = resources.configuration.locales[0].language == "ru"
        if (BuildConfig.DEMO) {
            container.scope.launch { DemoSeed.seedIfEmpty(container) }
            Start.tab = intent.getIntExtra("tab", 0); Start.open = intent.getStringExtra("open")
        }
        handle(intent)
        Daily.schedule(this)
        container.scope.launch { Alarms.syncAll(this@MainActivity); app.deskling.notify.Timer.restore(this@MainActivity) }
        // the launcher's long-press: «Записать дело» straight to the capture sheet
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(this, listOf(ShortcutInfoCompat.Builder(this, "capture")
                .setShortLabel(tr("Записать дело", "Jot down")).setLongLabel(tr("Записать дело", "Jot down a task"))
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(Intent(this, MainActivity::class.java).setAction(CAPTURE)).build()))
        }
        setContent {
            val settings: Settings? by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val sys = isSystemInDarkTheme()
            val dark = if (BuildConfig.SHOTS) false else when (settings?.theme) { "dark" -> true; "light" -> false; else -> sys }
            LaunchedEffect(dark) {
                val t = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(statusBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t), navigationBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t))
            }
            // reminders need the notification permission; asked once, after the office is open
            LaunchedEffect(settings?.onboarded) {
                if (settings?.onboarded == true && android.os.Build.VERSION.SDK_INT >= 33 && !BuildConfig.SHOTS &&
                    checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    askNotes.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            DeskTheme(dark) {
                settings?.let { s -> Say.fem = s.fem; if (s.onboarded) Root(s) else Onboarding() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** «Share → Контора» brings text for the capture sheet; the shortcut opens it empty; a reminder opens its task. */
    private fun handle(i: Intent?) {
        i ?: return
        when {
            i.action == Intent.ACTION_SEND -> Start.capture = listOfNotNull(i.getStringExtra(Intent.EXTRA_SUBJECT), i.getStringExtra(Intent.EXTRA_TEXT)).joinToString(" ").trim()
            i.action == CAPTURE -> Start.capture = ""
            i.getLongExtra("task", 0) > 0 -> Start.open = "task:${i.getLongExtra("task", 0)}"
            i.getBooleanExtra("timer", false) -> Start.open = "time"
        }
    }

    companion object { const val CAPTURE = "app.deskling.CAPTURE" }
}

/** Switches the app language: "" follows the phone, "ru" or "en" pins it. The activity restarts in the new language. */
fun setLanguage(tag: String) = AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
fun currentLanguage(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
