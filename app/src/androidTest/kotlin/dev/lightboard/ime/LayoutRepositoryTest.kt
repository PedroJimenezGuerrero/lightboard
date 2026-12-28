package dev.lightboard.ime

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lightboard.keyboard.KeyAction
import dev.lightboard.keyboard.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LayoutRepositoryTest {
    private val repository = LayoutRepository(InstrumentationRegistry.getInstrumentation().targetContext.assets)

    private fun dev.lightboard.keyboard.KeyboardLayout.texts() =
        rows.flatten().mapNotNull { (it.action as? KeyAction.Text)?.value }

    @Test fun everyCombinationLoads() {
        for (language in Language.entries) for (page in Page.entries) for (field in FieldKind.entries) {
            assertTrue("$language $page $field", repository.get(language, page, field).rows.isNotEmpty())
        }
    }

    @Test fun emailReplacesCommaWithAt() {
        val texts = repository.get(Language.EN, Page.LETTERS, FieldKind.EMAIL).texts()
        assertTrue("@" in texts)
        assertFalse("," in texts)
    }

    @Test fun urlUsesSlashAndDomainPopups() {
        val layout = repository.get(Language.EN, Page.LETTERS, FieldKind.URL)
        assertTrue("/" in layout.texts())
        val dot = layout.rows.flatten().first { it.action == KeyAction.Text(".") }
        assertEquals(listOf(".com", ".es", ".org", ".net"), dot.popups)
    }

    @Test fun sameRequestReturnsSameInstance() {
        assertSame(repository.get(Language.ES, Page.LETTERS, FieldKind.TEXT),
            repository.get(Language.ES, Page.LETTERS, FieldKind.TEXT))
    }

    @Test fun numberPadsHaveNoLongPressOptions() {
        for (page in listOf(Page.NUMBER, Page.PHONE)) {
            val keys = repository.get(Language.ES, page, FieldKind.NUMBER).rows.flatten()
            assertTrue("$page", keys.all { it.popups.isEmpty() })
        }
    }
}
