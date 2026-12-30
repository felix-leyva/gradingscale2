package de.felixlf.gradingscale2.uicomponents.sharing

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rules_title
import de.felixlf.gradingscale2.core.ui.resources.share_submit
import de.felixlf.gradingscale2.uicomponents.AppContact
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The sharing rules are what a teacher agrees to, so their text is pinned here (#298). */
class SharingRulesStringsTest {
    private val english = strings("values")
    private val translations = listOf("values-de", "values-es").associateWith(::strings)

    /** Word for word the text of the design. A change here raises SharingRules.VERSION once sharing is released. */
    @Test
    fun theEnglishRulesAreThePublishedText() {
        val published = listOf(
            "Everything you share is public. Others may copy it and change their copy, free of charge, for their " +
                "teaching. Their copies stay after you stop sharing.",
            "Your shares are linked by a random code, so that others can block you. A name under “Shared by” on one of " +
                "them also says who shared the others.",
            "Sharing needs you to be at least 18.",
            "Share only what you wrote yourself or are allowed to pass on.",
            "No names or details of students or other people.",
            "No insults, hate, threats or harassment. Nothing sexual, violent or illegal. No advertising.",
            "We remove what breaks these rules and can stop that person from sharing. You can report and block others.",
            "Questions or complaints: gradingscaleapp@gmail.com",
        )

        val shown = POINTS.map(english::getValue) + "${english.getValue("rules_contact")} ${AppContact.EMAIL}"

        assertEquals("Sharing rules", english.getValue("rules_title"))
        assertEquals(published, shown)
    }

    /** The age limit is a condition of sharing, so its translations are pinned too. */
    @Test
    fun theAgeLimitIsSaidInEveryLanguage() {
        assertEquals("Zum Teilen müssen Sie mindestens 18 Jahre alt sein.", translations.getValue("values-de")["rules_adult"])
        assertEquals("Para compartir debes tener al menos 18 años.", translations.getValue("values-es")["rules_adult"])
    }

    @Test
    fun germanAndSpanishHaveEveryStringOfTheStep_allTranslated() {
        val step = english.keys.filter { it.startsWith("rules_") }.toSet()
        assertEquals(POINTS.toSet() + CHROME, step)

        translations.forEach { (folder, translated) ->
            assertEquals(step, translated.keys.filter { it.startsWith("rules_") }.toSet(), folder)
            step.forEach { key -> assertNotEquals(english.getValue(key), translated.getValue(key), "$folder $key") }
        }
    }

    /** As the app reads them: in the language of the device, and in English for what has no translation. */
    @Test
    fun theDeviceLanguagePicksTheTranslation() = runBlocking {
        val before = Locale.getDefault()
        try {
            mapOf("de-AT" to "values-de", "es-MX" to "values-es", "fr-FR" to "values").forEach { (tag, folder) ->
                Locale.setDefault(Locale.forLanguageTag(tag))

                assertEquals((translations[folder] ?: english).getValue("rules_title"), getString(Res.string.rules_title), tag)
                assertEquals(english.getValue("share_submit"), getString(Res.string.share_submit), tag)
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    private fun strings(folder: String): Map<String, String> {
        val file = File("src/commonMain/composeResources/$folder/strings.xml")
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until nodes.length)
            .map { nodes.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent }
    }

    private companion object {
        val POINTS = listOf(
            "rules_public",
            "rules_linked",
            "rules_adult",
            "rules_own_work",
            "rules_no_people",
            "rules_no_abuse",
            "rules_removal",
        )
        val CHROME = setOf(
            "rules_title",
            "rules_changed",
            "rules_contact",
            "rules_accept",
            "rules_cancel",
            "rules_close",
            "rules_not_saved",
        )
    }
}
