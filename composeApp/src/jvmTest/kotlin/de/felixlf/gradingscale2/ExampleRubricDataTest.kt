package de.felixlf.gradingscale2

import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The file which the owner uploads (#350): the app leaves out what it cannot use, so a mistake in it would show nowhere else. */
class ExampleRubricDataTest {
    private val resources = File("../core/ui/src/commonMain/composeResources")
    private val stringFiles = mapOf("en" to "values", "es" to "values-es", "de" to "values-de")
        .mapValues { (_, folder) -> resources.resolve("$folder/strings.xml").readText() }
    private val examples: Map<String, Map<String, ExampleRubric>> =
        Json.decodeFromString(File("../firebase/catalogue/exampleRubrics.v1.json").readText())
    private val all = examples.flatMap { (language, byId) -> byId.map { (id, example) -> "$language/$id" to example } }

    @Test
    fun `every example becomes a rubric`() {
        assertEquals(emptyList(), all.filter { (id, example) -> example.toRubric(id, "scale").isNone() }.map { it.first })
    }

    @Test
    fun `every text is there and fits`() {
        all.forEach { (id, example) ->
            example.criteria.forEach { criterion -> assertEquals(4, criterion.texts.size, "$id ${criterion.name}") }
            val texts = example.criteria.flatMap { it.texts + it.name } + example.levels.map { it.name } + example.name
            assertTrue(texts.none { it.isBlank() }, id)
            assertTrue(texts.all { it.length <= LONGEST_SYNCED_TEXT }, id)
        }
    }

    @Test
    fun `each language with strings has the same five examples`() {
        assertEquals(stringFiles.keys, examples.keys)
        assertEquals((1..5).toList(), examples.getValue("en").values.map { it.order }.sorted())

        val shapes = examples.mapValues { (_, byId) -> byId.mapValues { shapeOf(it.value) } }
        shapes.forEach { (language, shape) -> assertEquals(shapes["en"], shape, language) }
    }

    /** What does not depend on the language. */
    private fun shapeOf(example: ExampleRubric): List<Any> =
        listOf(example.order, example.levels.map { it.start }, example.criteria.map { it.weight })

    @Test
    fun `the levels are called as the app calls its own`() {
        examples.forEach { (language, byId) ->
            val names = listOf("excellent", "good", "basic", "not_yet").map { label ->
                stringFiles.getValue(language).substringAfter("""<string name="rubric_level_preset_$label">""").substringBefore("</string>")
            }
            byId.forEach { (id, example) -> assertEquals(names, example.levels.map { it.name }, "$language/$id") }
        }
    }

    @Test
    fun `the example inside the app is the one on the server`() {
        val bundled: Map<String, BundledExample> = Json.decodeFromString(resources.resolve("files/example_rubric.json").readText())

        assertEquals(examples.mapValues { it.value.getValue("oral-presentation") }, bundled.mapValues { it.value.rubric })
    }

    private companion object {
        /** The rules of sync refuse a longer one. */
        const val LONGEST_SYNCED_TEXT = 1_000
    }
}
