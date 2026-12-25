package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.customLevels
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubricOnKmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withNewGradeIds
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EvaluationBlockerRuleTest {
    private val noLevels = storedRubric(levelMode = LevelMode.Custom(persistentListOf()))

    private fun blockerOf(rubric: Rubric) = EvaluationBlockerRule.of(RubricDraft.fromRubric(rubric), grundschule)

    @Test
    fun of_namesTheReason() {
        assertEquals(null, blockerOf(storedRubric()))
        assertEquals(null, blockerOf(storedRubric(levelMode = LevelMode.Custom(customLevels))))
        assertEquals(EvaluationBlocker.NoValidLevels, blockerOf(noLevels))
        assertEquals(EvaluationBlocker.NoGradeScale, EvaluationBlockerRule.of(RubricDraft.fromRubric(storedRubric()), null))
        assertEquals(
            EvaluationBlocker.NoGradeScale,
            EvaluationBlockerRule.of(RubricDraft.fromRubric(noLevels), null),
            "the scale comes first",
        )
        val withoutGrades = grundschule.copy(grades = persistentListOf())
        assertEquals(EvaluationBlocker.NoValidLevels, EvaluationBlockerRule.of(RubricDraft.fromRubric(storedRubric()), withoutGrades))
    }

    /** The scale of the rubric is looked up by its id: another one in the list, also a first one, does not help. */
    @Test
    fun isUsable_needsItsOwnScaleAndLevelsAndNoDraft() {
        val kmkLast = scales.filter { it.id != kmk.id } + kmk
        assertTrue(EvaluationBlockerRule.isUsable(storedRubricOnKmk(), kmkLast))
        assertFalse(EvaluationBlockerRule.isUsable(storedRubricOnKmk(), kmkLast.dropLast(1)))
        assertFalse(EvaluationBlockerRule.isUsable(storedRubric(gradeScaleId = "deleted"), scales))
        assertFalse(EvaluationBlockerRule.isUsable(noLevels, scales))
        assertFalse(EvaluationBlockerRule.isUsable(storedRubric(isDraft = true), scales))
        assertFalse(EvaluationBlockerRule.isUsable(storedRubric(), emptyList()))

        val brokenKmk = scales.map { if (it.id == kmk.id) it.copy(grades = persistentListOf()) else it }
        assertFalse(EvaluationBlockerRule.isUsable(storedRubricOnKmk(), brokenKmk))
        assertTrue(EvaluationBlockerRule.isUsable(storedRubric(), brokenKmk))

        val recreated = scales.map { it.withNewGradeIds() }
        assertFalse(EvaluationBlockerRule.isUsable(storedRubric(), recreated), "its scale was deleted, this one has other grades")
        assertTrue(EvaluationBlockerRule.isUsable(storedRubric(levelMode = LevelMode.Custom(customLevels)), recreated))
    }
}
