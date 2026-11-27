package app.deskling

import app.deskling.data.Folder
import app.deskling.data.tagsOf
import app.deskling.domain.Parse
import org.junit.Assert.assertEquals
import org.junit.Test

class TagsTest {
    @Test fun cleansWhatIsTyped() {
        assertEquals(listOf("Клиенты", "продвижение"), tagsOf(" Клиенты, #продвижение ,клиенты,, ; "))
        assertEquals(emptyList<String>(), tagsOf(""))
    }

    @Test fun folderReadsItsTags() {
        val f = Folder(title = "Инстаграм", species = "seal", name = "", color = 0, since = 0, tags = "продвижение, соцсети")
        assertEquals(listOf("продвижение", "соцсети"), f.tagList)
    }

    @Test fun plusWordIsATag() {
        val d = Parse.read("Пост про скидки +продвижение +инстаграм завтра", 20000, 12 * 60)
        assertEquals("Пост про скидки", d.title)
        assertEquals(listOf("продвижение", "инстаграм"), d.tags)
    }

    @Test fun plusNumberStaysAPhone() {
        val d = Parse.read("Позвонить +7 999 123", 20000, 12 * 60)
        assertEquals(emptyList<String>(), d.tags)
        assertEquals(true, d.title.contains("+7"))
    }
}
