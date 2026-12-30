package de.felixlf.gradingscale2.entities.examples

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import de.felixlf.gradingscale2.entities.models.rubric.Criterion as RubricCriterion

class ExampleRubricTest {
    private fun example(
        weights: List<Int> = listOf(60, 40),
        starts: List<Int> = listOf(85, 65, 45, 0),
        textCount: Int = starts.size,
    ) = ExampleRubric(
        order = 1,
        name = "Oral presentation",
        levels = starts.mapIndexed { index, start -> ExampleRubric.Level("Level $index", start) }.toPersistentList(),
        criteria = weights.mapIndexed { index, weight ->
            ExampleRubric.Criterion("Criterion $index", weight, List(textCount) { "text $index/$it" }.toPersistentList())
        }.toPersistentList(),
    )

    private fun ExampleRubric.rubricOrNull(id: String = "example-a"): Rubric? = toRubric(id, "scale").getOrNull()

    @Test
    fun `every part arrives in the rubric`() {
        val rubric = example(weights = listOf(70, 30), starts = listOf(50, 0)).rubricOrNull()

        assertEquals(
            Rubric(
                id = "example-a",
                name = "Oral presentation",
                subject = null,
                gradeScaleId = "scale",
                levelMode = LevelMode.Custom(
                    persistentListOf(CustomLevel("example-a-l1", "Level 0", 0.5), CustomLevel("example-a-l2", "Level 1", 0.0)),
                ),
                criteria = persistentListOf(
                    RubricCriterion("example-a-c1", "Criterion 0", 0.7),
                    RubricCriterion("example-a-c2", "Criterion 1", 0.3),
                ),
                descriptors = persistentListOf(
                    Descriptor("example-a", "example-a-c1", "example-a-l1", "text 0/0"),
                    Descriptor("example-a", "example-a-c1", "example-a-l2", "text 0/1"),
                    Descriptor("example-a", "example-a-c2", "example-a-l1", "text 1/0"),
                    Descriptor("example-a", "example-a-c2", "example-a-l2", "text 1/1"),
                ),
                isDraft = false,
            ),
            rubric,
        )
    }

    @Test
    fun `six criteria on four levels give 24 texts and ids that no other copy has`() {
        val example = example(weights = listOf(30, 20, 15, 15, 10, 10))

        val first = assertNotNull(example.rubricOrNull("example-1"))
        val second = assertNotNull(example.rubricOrNull("example-2"))

        assertEquals(24, first.descriptors.size)
        assertEquals(listOf(0.85, 0.65, 0.45, 0.0), (first.levelMode as LevelMode.Custom).levels.map { it.startPercent })
        assertTrue(RubricStructureValidator.isValid(first))
        assertTrue(first.allCriterionIds.intersect(second.allCriterionIds).isEmpty())
        assertTrue(first.levelIds().intersect(second.levelIds()).isEmpty())
    }

    private fun Rubric.levelIds(): Set<String> = (levelMode as LevelMode.Custom).levels.map { it.id }.toSet()

    @Test
    fun `the weights have to sum to exactly 100`() {
        assertNull(example(weights = listOf(60, 39)).rubricOrNull())
        assertNotNull(example(weights = listOf(60, 40)).rubricOrNull())
        assertNull(example(weights = listOf(60, 41)).rubricOrNull())
        assertNull(example(weights = emptyList()).rubricOrNull())
    }

    @Test
    fun `each weight is in 0 to 100 even if the sum is right`() {
        assertNull(example(weights = listOf(110, -10)).rubricOrNull())
        assertNull(example(weights = listOf(-10, 60, 50)).rubricOrNull())
        assertNull(example(weights = listOf(Int.MAX_VALUE, Int.MAX_VALUE, 102)).rubricOrNull())
        assertNotNull(example(weights = listOf(100, 0)).rubricOrNull())
    }

    @Test
    fun `there are at least two levels`() {
        assertNull(example(starts = emptyList()).rubricOrNull())
        assertNull(example(starts = listOf(0)).rubricOrNull())
        assertNotNull(example(starts = listOf(1, 0)).rubricOrNull())
    }

    @Test
    fun `the starts fall from at most 100 to 0`() {
        listOf(listOf(100, 50, 0), listOf(51, 50, 0)).forEach { assertNotNull(example(starts = it).rubricOrNull(), "$it") }
        listOf(
            listOf(101, 50, 0),
            listOf(50, 50, 0),
            listOf(50, 60, 0),
            listOf(80, 50, 1),
            listOf(80, 0, 0),
            listOf(80, -5, 0),
        ).forEach { assertNull(example(starts = it).rubricOrNull(), "$it") }
    }

    @Test
    fun `texts follow the order of the levels, whatever their number`() {
        val short = assertNotNull(example(weights = listOf(100), textCount = 3).rubricOrNull())
        val long = assertNotNull(example(weights = listOf(100), textCount = 5).rubricOrNull())

        assertEquals(listOf("l1" to "text 0/0", "l2" to "text 0/1", "l3" to "text 0/2"), short.textsByLevel())
        assertEquals(
            listOf("l1" to "text 0/0", "l2" to "text 0/1", "l3" to "text 0/2", "l4" to "text 0/3"),
            long.textsByLevel(),
        )
    }

    private fun Rubric.textsByLevel() = descriptors.map { it.levelKey.removePrefix("$id-") to it.text }

    @Test
    fun `the JSON is the one on the server`() {
        val json = """{"order":2,"name":"Teamwork","levels":[{"name":"Good","start":50},{"name":"Not yet","start":0}],""" +
            """"criteria":[{"name":"Effort","weight":100,"texts":["Much","Little"]}]}"""

        val example = Json.decodeFromString<ExampleRubric>(json)

        assertEquals(
            ExampleRubric(
                order = 2,
                name = "Teamwork",
                levels = persistentListOf(ExampleRubric.Level("Good", 50), ExampleRubric.Level("Not yet", 0)),
                criteria = persistentListOf(ExampleRubric.Criterion("Effort", 100, persistentListOf("Much", "Little"))),
            ),
            example,
        )
        assertEquals(json, Json.encodeToString(example))
        assertFalse(assertNotNull(example.rubricOrNull()).isDraft)
    }
}
