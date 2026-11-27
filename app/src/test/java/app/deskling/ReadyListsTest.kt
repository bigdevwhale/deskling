package app.deskling

import app.deskling.data.Checklist
import app.deskling.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Ready lists of steps live in the settings, so they go into the backup with them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReadyListsTest {
    @Test fun keptThroughTheSettingsFile() {
        val s = Settings(lists = listOf(Checklist("Публикация поста", listOf("Текст", "Картинка", "Хэштеги"))), folderLists = mapOf("3" to "Публикация поста"))
        val back = Settings.of(s.json())
        assertEquals(s.lists, back.lists)
        assertEquals(s.folderLists, back.folderLists)
        assertEquals(listOf("Текст", "Картинка", "Хэштеги"), back.list("публикация поста")?.items)
    }

    @Test fun oldSettingsHaveNone() {
        val back = Settings.of(Settings().json().apply { remove("lists"); remove("folderLists") })
        assertEquals(emptyList<Checklist>(), back.lists)
        assertEquals(emptyMap<String, String>(), back.folderLists)
    }
}
