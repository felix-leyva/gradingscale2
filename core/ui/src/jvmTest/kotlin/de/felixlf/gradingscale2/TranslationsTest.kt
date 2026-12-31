package de.felixlf.gradingscale2

import org.w3c.dom.Element
import org.w3c.dom.NodeList
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals

/** A missing translation shows in English without any error, so only this notices it (#404). */
class TranslationsTest {
    private val english = placeholdersByText("values")
    private val translations = listOf("values-de", "values-es").associateWith(::placeholdersByText)

    @Test
    fun germanAndSpanishHaveEveryText() {
        val expected = english.keys.filterNot(::isEnglishOnly).toSet()

        translations.forEach { (folder, translated) ->
            assertEquals(emptySet(), expected - translated.keys, "missing in $folder")
        }
    }

    /** A plural also needs the same quantities, and a list the same length. */
    @Test
    fun translationsTakeTheSamePlaceholders() {
        translations.forEach { (folder, translated) ->
            translated.forEach { (text, placeholders) -> assertEquals(english[text], placeholders, "$folder $text") }
        }
    }

    /** Previews of the rubric colours, and an error which only development builds can show (#374). */
    private fun isEnglishOnly(text: String): Boolean {
        val name = text.substringAfter('/')
        return name.startsWith("rubric_colors_") || name == "account_error_not_a_test_account"
    }

    /** By "tag/name", as a string and a plural may share a name. */
    private fun placeholdersByText(folder: String): Map<String, Map<String, Set<String>>> {
        val file = File("src/commonMain/composeResources/$folder/strings.xml")
        val resources = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        return resources.childNodes.elements().associate { text ->
            "${text.tagName}/${text.getAttribute("name")}" to placeholdersByItem(text)
        }
    }

    private fun placeholdersByItem(text: Element): Map<String, Set<String>> {
        if (text.tagName == "string") return mapOf("" to placeholdersIn(text))
        return text.getElementsByTagName("item").elements()
            .mapIndexed { index, item -> item.getAttribute("quantity").ifEmpty { "$index" } to placeholdersIn(item) }
            .toMap()
    }

    private fun placeholdersIn(element: Element): Set<String> =
        PLACEHOLDER.findAll(element.textContent).map { it.value }.toSet()

    private fun NodeList.elements(): List<Element> = (0 until length).map(::item).filterIsInstance<Element>()

    private companion object {
        val PLACEHOLDER = Regex("""%\d+\$[sd]""")
    }
}
