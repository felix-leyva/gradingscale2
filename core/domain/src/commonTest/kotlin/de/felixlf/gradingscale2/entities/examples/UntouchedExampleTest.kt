package de.felixlf.gradingscale2.entities.examples

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import de.felixlf.gradingscale2.entities.models.rubric.Criterion as RubricCriterion

/** Saying "untouched" wrongly loses what a teacher has written. */
class UntouchedExampleTest {
    private fun bundled(scaleId: String, name: String, criteria: List<String>) = BundledExample(
        gradeScaleId = scaleId,
        rubric = ExampleRubric(
            order = 1,
            name = name,
            levels = persistentListOf(ExampleRubric.Level("$name high", 85), ExampleRubric.Level("$name low", 0)),
            criteria = criteria.mapIndexed { place, criterion ->
                ExampleRubric.Criterion(criterion, if (place == 0) 70 else 30, persistentListOf("$criterion 1", "$criterion 2"))
            }.toPersistentList(),
        ),
    )

    private val german = bundled("scale-de", "Präsentation", listOf("Inhalt", "Sprache"))
    private val english = bundled("scale-en", "Presentation", listOf("Content", "Speaking"))
    private val sut = UntouchedExample(persistentListOf(english, german))

    private fun BundledExample.installed(id: String = ExampleRubricId.PREINSTALLED): Rubric =
        assertNotNull(rubric.toRubric(id, gradeScaleId).getOrNull())

    private val installed = german.installed()
    private val levels = (installed.levelMode as LevelMode.Custom).levels

    private fun Rubric.withLevel(change: (CustomLevel) -> CustomLevel) =
        copy(levelMode = LevelMode.Custom(levels.set(0, change(levels[0]))))

    private fun Rubric.withDescriptors(change: PersistentList<Descriptor>.() -> List<Descriptor>) =
        copy(descriptors = descriptors.change().toPersistentList())

    private fun Rubric.withCriteria(change: PersistentList<RubricCriterion>.() -> List<RubricCriterion>) =
        copy(criteria = criteria.change().toPersistentList())

    @Test
    fun `the example of each language is untouched`() {
        assertTrue(sut.isUntouched(installed))
        assertTrue(sut.isUntouched(english.installed()))
        assertEquals(listOf(false, true), listOf(installed.copy(name = "Mine"), installed).map { sut.isUntouched(it) })
    }

    @Test
    fun `the order of the texts says nothing`() {
        assertTrue(sut.isUntouched(installed.withDescriptors { reversed() }))
        assertTrue(sut.isUntouched(installed.withDescriptors { sortedBy { it.levelKey } }))
    }

    @Test
    fun `any change makes it work of the teacher`() {
        val texts = installed.descriptors
        mapOf(
            "name" to installed.copy(name = "Vortrag"),
            "subject" to installed.copy(subject = "Deutsch"),
            "empty subject" to installed.copy(subject = ""),
            "scale" to installed.copy(gradeScaleId = "scale-en"),
            "draft" to installed.copy(isDraft = true),
            "levels of a deleted scale" to installed.copy(deletedScaleLevels = levels),
            "one level per grade" to installed.copy(levelMode = LevelMode.OnePerGrade),
            "level name" to installed.withLevel { it.copy(name = "Top") },
            "level start" to installed.withLevel { it.copy(startPercent = 0.86) },
            "level removed" to installed.copy(levelMode = LevelMode.Custom(levels.removingAt(1))),
            "weights" to installed.withCriteria { listOf(first().copy(weight = 0.6), last().copy(weight = 0.4)) },
            "criterion name" to installed.withCriteria { listOf(first().copy(name = "Fakten"), last()) },
            "criterion added" to installed.withCriteria { this + RubricCriterion("new", "Neu", 0.0) },
            "criterion removed" to installed.withCriteria { listOf(first().copy(weight = 1.0)) },
            "criteria reordered" to installed.withCriteria { reversed() },
            "criterion split" to installed.withCriteria {
                listOf(first().copy(subCriteria = persistentListOf(RubricCriterion("a", "A", 0.5), RubricCriterion("b", "B", 0.5))), last())
            },
            "text changed" to installed.withDescriptors { listOf(first().copy(text = "Anders")) + drop(1) },
            "text cleared" to installed.withDescriptors { listOf(first().copy(text = "")) + drop(1) },
            "text removed" to installed.withDescriptors { drop(1) },
            "text doubled" to installed.withDescriptors { this + texts.first() },
            "texts of two levels swapped" to installed.withDescriptors {
                listOf(first().copy(text = this[1].text), this[1].copy(text = first().text)) + drop(2)
            },
        ).forEach { (change, rubric) -> assertFalse(sut.isUntouched(rubric), change) }
    }

    @Test
    fun `the texts of one language on the scale of another are work of the teacher`() {
        assertFalse(sut.isUntouched(installed.copy(gradeScaleId = english.gradeScaleId)))
        assertFalse(sut.isUntouched(english.installed().copy(gradeScaleId = german.gradeScaleId)))
    }

    @Test
    fun `an imported copy with the same content is work of the teacher`() {
        assertFalse(sut.isUntouched(german.installed(id = ExampleRubricId.of("3f0a"))))
        assertFalse(sut.isUntouched(installed.copy(id = ExampleRubricId.of("3f0a"))))
    }

    @Test
    fun `without a shipped example nothing is untouched`() {
        val unusable = BundledExample("scale-de", german.rubric.copy(criteria = persistentListOf()))

        assertFalse(UntouchedExample(persistentListOf()).isUntouched(installed))
        assertFalse(UntouchedExample(persistentListOf(unusable)).isUntouched(installed))
        assertTrue(UntouchedExample(persistentListOf(unusable, german)).isUntouched(installed))
    }
}
