package de.felixlf.gradingscale2.entities.examples

import arrow.core.None
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.util.AppLanguage
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.entities.util.ResourceAppLanguage
import de.felixlf.gradingscale2.entities.util.ResourceGradeScaleGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The example of a new install (#350), in every language that has strings. */
class BundledExampleRubricTest {
    private object TestDispatchers : DispatcherProvider {
        override val main = Dispatchers.Unconfined
        override val immediate = Dispatchers.Unconfined
        override val io = Dispatchers.Unconfined
    }

    private val languages = File("src/commonMain/composeResources").listFiles().orEmpty()
        .filter { it.name == "values" || it.name.startsWith("values-") }
        // The unqualified folder holds the English texts.
        .associateBy { it.name.substringAfter("values-", missingDelimiterValue = "en") }

    private suspend fun example(language: String): BundledExample? =
        ResourceBundledExampleRubric(AppLanguage { language }, TestDispatchers).load().getOrNull()

    private suspend fun shippedScales(): List<GradeScale> = ResourceGradeScaleGenerator(TestDispatchers).getGradeScales()

    @Test
    fun `every folder with strings names its own language`() {
        assertEquals(setOf("en", "es", "de"), languages.keys)
        languages.forEach { (language, folder) ->
            val named = Regex("""<string name="content_language">([^<]*)</string>""").find(folder.resolve("strings.xml").readText())
            assertEquals(language, named?.groupValues?.get(1), folder.name)
        }
    }

    @Test
    fun `the language is the one of the shown strings`() = runTest {
        val previous = Locale.getDefault()
        try {
            mapOf("es-MX" to "es", "de-DE" to "de", "en-GB" to "en", "fr-FR" to "en").forEach { (device, shown) ->
                Locale.setDefault(Locale.forLanguageTag(device))
                assertEquals(shown, ResourceAppLanguage()(), device)
            }
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `every language has an example that becomes a rubric`() = runTest {
        languages.keys.forEach { language ->
            val example = assertNotNull(example(language), language)
            assertTrue(example.rubric.toRubric(ExampleRubricId.PREINSTALLED, example.gradeScaleId).isSome(), language)
        }
        assertEquals(languages.size, languages.keys.map { example(it)?.rubric?.name }.toSet().size)
    }

    @Test
    fun `another language has none`() = runTest {
        assertEquals(None, ResourceBundledExampleRubric(AppLanguage { "fr" }, TestDispatchers).load())
    }

    /** A device may have been set up in a language that it no longer shows. */
    @Test
    fun `all languages are given whatever the app shows`() = runTest {
        val expected = languages.keys.map { assertNotNull(example(it), it) }.toSet()

        listOf("de", "en", "fr").forEach { shown ->
            assertEquals(expected, ResourceBundledExampleRubric(AppLanguage { shown }, TestDispatchers).all().toSet(), shown)
        }
    }

    @Test
    fun `the scale is one of every new install`() = runTest {
        val retired = ResourceGradeScaleGenerator(TestDispatchers).getRetiredGradeScales().map { it.id }.toSet()
        val shipped = shippedScales().map { it.id }.toSet()

        languages.keys.forEach { language ->
            val scaleId = assertNotNull(example(language), language).gradeScaleId
            assertTrue(scaleId in shipped, "$language $scaleId")
            assertFalse(scaleId in retired, "$language $scaleId")
        }
    }

    @Test
    fun `the German levels split no grade`() = runTest {
        val example = assertNotNull(example("de"))
        val scale = shippedScales().first { it.id == example.gradeScaleId }

        val thresholds = scale.grades.map { (it.percentage * 100).roundToInt() }.toSet()
        val starts = example.rubric.levels.map { it.start }.filter { it > 0 }

        assertEquals(listOf(85, 65, 45), starts)
        assertEquals(emptyList(), starts.filterNot { it in thresholds })
    }
}
