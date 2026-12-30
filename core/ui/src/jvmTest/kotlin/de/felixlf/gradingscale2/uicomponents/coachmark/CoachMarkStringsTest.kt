package de.felixlf.gradingscale2.uicomponents.coachmark

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A text missing in one language would silently show in English there. */
class CoachMarkStringsTest {
    private fun coachMarkTexts(folder: String): Map<String, String> {
        val file = File("src/commonMain/composeResources/$folder/strings.xml")
        val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until strings.length)
            .map { strings.item(it) as Element }
            .filter { it.getAttribute("name").startsWith("coach_mark_") }
            .associate { it.getAttribute("name") to it.textContent }
    }

    @Test
    fun everyText_existsInTheThreeLanguages() {
        val english = coachMarkTexts("values")
        // The sentence of each target, and Skip, Next, Done and the progress.
        assertEquals(CoachMarkTarget.entries.size + 4, english.size)

        listOf("values", "values-es", "values-de").forEach { folder ->
            val texts = coachMarkTexts(folder)
            assertEquals(english.keys, texts.keys, folder)
            assertTrue(texts.values.none { it.isBlank() }, folder)
        }
    }
}
