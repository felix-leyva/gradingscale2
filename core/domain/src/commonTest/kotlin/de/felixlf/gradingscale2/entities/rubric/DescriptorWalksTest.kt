package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Typing, clearing and changing between three scales in any order: a text may only go out of sight with a message. */
class DescriptorWalksTest {
    private val leafIds = listOf("a", "b", "c")
    private val criteria = persistentListOf(
        Criterion("main", "Main", 0.5, persistentListOf(Criterion("a", "A", 0.5), Criterion("b", "B", 0.5))),
        Criterion("c", "C", 0.5),
    )

    private fun scale(random: Random, id: String): GradeScale = GradeScale(
        id = id,
        gradeScaleName = id,
        totalPoints = 10.0,
        grades = (1..random.nextInt(2, 25)).map { grade ->
            val percentage = random.nextInt(0, 201) / 200.0
            Grade(namedGrade = "$grade", percentage = percentage, idOfGradeScale = id, nameOfScale = id, uuid = "$id-$grade")
        }.toPersistentList(),
    )

    /** What would be saved: every paragraph of a criterion. */
    private fun RubricDraft.paragraphs(scale: GradeScale): Map<String, List<String>> {
        val saved = toRubricForSave(scale, isDraft = false).descriptors.filter { it.text.isNotBlank() }
        return leafIds.associateWith { leaf -> saved.filter { it.criterionId == leaf }.flatMap { it.text.split("\n\n") } }
    }

    @Test
    fun randomWays_withClearedCells_neverLoseATextInSilence() = repeat(WAYS) { seed ->
        val random = Random(seed)
        val scales = listOf("A", "B", "C").map { scale(random, it) }
        val start = RubricDraft.fromRubric(Rubric(id = "r", name = "", gradeScaleId = "A", criteria = criteria))
        (1..STEPS).fold(Position(start, scales.first(), way = "seed $seed")) { position, step ->
            if (random.nextInt(3) > 0) {
                position.edited(random, step)
            } else {
                position.moved(scales.filter { it != position.scale }.random(random))
            }
        }
    }

    private fun Position.edited(random: Random, step: Int): Position {
        val edit = DescriptorEdit(
            criterionId = leafIds.random(random),
            levelKey = Levels.forGradeScale(scale).random(random).key,
            text = if (random.nextInt(4) == 0) "" else "text $step",
        )
        return copy(draft = draft.withDescriptorEdit(edit), way = "$way, ${edit.criterionId} ${edit.levelKey} '${edit.text}'")
    }

    private fun Position.moved(target: GradeScale): Position {
        val before = draft.paragraphs(scale)
        val (moved, outcome) = draft.withGradeScale(target, scale)
        val after = moved.paragraphs(target)
        val wayThere = "$way, to ${target.id}: $outcome"

        val hasLostText = before.any { (leaf, texts) -> !after.getValue(leaf).containsAll(texts) }
        if (hasLostText) assertEquals(ScaleChangeOutcome.DescriptorsRestored, outcome, wayThere)
        val cells = moved.rubric.descriptors.map { DescriptorCell(it.criterionId, it.levelKey) }
        assertEquals(cells.distinct(), cells, wayThere)
        assertTrue(moved.rubric.deletedScaleLevels.isEmpty())
        return Position(moved, target, wayThere)
    }

    private data class Position(val draft: RubricDraft, val scale: GradeScale, val way: String)

    private companion object {
        const val WAYS = 400
        const val STEPS = 14
    }
}
