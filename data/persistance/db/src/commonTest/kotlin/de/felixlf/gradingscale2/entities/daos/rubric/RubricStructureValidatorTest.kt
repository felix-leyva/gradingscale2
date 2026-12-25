package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricStructureValidatorTest {

    private val validRubric = Rubric(
        id = "r-1",
        name = "Oral exam",
        gradeScaleId = "de-1-6",
        levelMode = LevelMode.Custom(
            persistentListOf(CustomLevel("cl-1", "Excellent", 0.8), CustomLevel("cl-2", "Not yet", 0.0)),
        ),
        criteria = persistentListOf(
            Criterion("c-exec", "Execution", 0.4),
            Criterion(
                id = "c-vocab",
                name = "Vocabulary",
                weight = 0.6,
                subCriteria = persistentListOf(Criterion("c-range", "Range", 0.5), Criterion("c-choice", "Choice", 0.5)),
            ),
        ),
    )

    @Test
    fun accepts_valid_nested_custom_rubric_one_per_grade_and_empty_rubric() {
        assertTrue(RubricStructureValidator.isValid(validRubric))
        assertTrue(RubricStructureValidator.isValid(validRubric.copy(levelMode = LevelMode.OnePerGrade)))
        assertTrue(RubricStructureValidator.isValid(validRubric.copy(criteria = persistentListOf())))
        assertTrue(RubricStructureValidator.isValid(validRubric.copy(levelMode = LevelMode.Custom(persistentListOf()))))
    }

    @Test
    fun rejects_blank_main_or_sub_criterion_ids() {
        val blankMain = validRubric.copy(
            criteria = persistentListOf(Criterion("c-ok", "Ok", 0.5), Criterion("  ", "Blank", 0.5)),
        )
        val blankSub = validRubric.copy(
            criteria = persistentListOf(
                Criterion("c-main", "Main", 1.0, persistentListOf(Criterion("c-ok", "Ok", 0.5), Criterion("", "Blank", 0.5))),
            ),
        )
        assertFalse(RubricStructureValidator.isValid(blankMain))
        assertFalse(RubricStructureValidator.isValid(blankSub))
    }

    @Test
    fun rejects_duplicate_ids_between_mains_between_subs_and_across_levels() {
        val duplicateMains = validRubric.copy(
            criteria = persistentListOf(Criterion("c-1", "A", 0.5), Criterion("c-1", "B", 0.5)),
        )
        val subDuplicatesParent = validRubric.copy(
            criteria = persistentListOf(Criterion("c-1", "A", 1.0, persistentListOf(Criterion("c-1", "Sub", 1.0)))),
        )
        val subDuplicatesOtherMain = validRubric.copy(
            criteria = persistentListOf(
                Criterion("c-leaf", "Leaf", 0.5),
                Criterion("c-parent", "Parent", 0.5, persistentListOf(Criterion("c-leaf", "Sub", 1.0))),
            ),
        )
        assertFalse(RubricStructureValidator.isValid(duplicateMains))
        assertFalse(RubricStructureValidator.isValid(subDuplicatesParent))
        assertFalse(RubricStructureValidator.isValid(subDuplicatesOtherMain))
    }

    @Test
    fun rejects_blank_or_duplicate_custom_level_ids() {
        val blankLevel = validRubric.copy(
            levelMode = LevelMode.Custom(persistentListOf(CustomLevel("cl-1", "A", 0.8), CustomLevel(" ", "B", 0.0))),
        )
        val duplicateLevel = validRubric.copy(
            levelMode = LevelMode.Custom(persistentListOf(CustomLevel("cl-1", "A", 0.8), CustomLevel("cl-1", "B", 0.0))),
        )
        assertFalse(RubricStructureValidator.isValid(blankLevel))
        assertFalse(RubricStructureValidator.isValid(duplicateLevel))
    }

    @Test
    fun checks_the_level_ids_of_a_deleted_scale() {
        val onePerGrade = validRubric.copy(levelMode = LevelMode.OnePerGrade)
        val top = CustomLevel("grade-1", "1", 0.5)
        assertTrue(RubricStructureValidator.isValid(onePerGrade.copy(deletedScaleLevels = persistentListOf(top, top.copy(id = "grade-2")))))
        assertFalse(RubricStructureValidator.isValid(onePerGrade.copy(deletedScaleLevels = persistentListOf(top, top.copy(name = "2")))))
        assertFalse(RubricStructureValidator.isValid(onePerGrade.copy(deletedScaleLevels = persistentListOf(top, top.copy(id = " ")))))
    }
}
