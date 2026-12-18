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
            persistentListOf(CustomLevel("cl-1", "Excellent", 80), CustomLevel("cl-2", "Not yet", 0)),
        ),
        criteria = persistentListOf(
            Criterion("c-exec", "Execution", 40),
            Criterion(
                id = "c-vocab",
                name = "Vocabulary",
                weight = 60,
                subCriteria = persistentListOf(Criterion("c-range", "Range", 50), Criterion("c-choice", "Choice", 50)),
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
            criteria = persistentListOf(Criterion("c-ok", "Ok", 50), Criterion("  ", "Blank", 50)),
        )
        val blankSub = validRubric.copy(
            criteria = persistentListOf(
                Criterion("c-main", "Main", 100, persistentListOf(Criterion("c-ok", "Ok", 50), Criterion("", "Blank", 50))),
            ),
        )
        assertFalse(RubricStructureValidator.isValid(blankMain))
        assertFalse(RubricStructureValidator.isValid(blankSub))
    }

    @Test
    fun rejects_duplicate_ids_between_mains_between_subs_and_across_levels() {
        val duplicateMains = validRubric.copy(
            criteria = persistentListOf(Criterion("c-1", "A", 50), Criterion("c-1", "B", 50)),
        )
        val subDuplicatesParent = validRubric.copy(
            criteria = persistentListOf(Criterion("c-1", "A", 100, persistentListOf(Criterion("c-1", "Sub", 100)))),
        )
        val subDuplicatesOtherMain = validRubric.copy(
            criteria = persistentListOf(
                Criterion("c-leaf", "Leaf", 50),
                Criterion("c-parent", "Parent", 50, persistentListOf(Criterion("c-leaf", "Sub", 100))),
            ),
        )
        assertFalse(RubricStructureValidator.isValid(duplicateMains))
        assertFalse(RubricStructureValidator.isValid(subDuplicatesParent))
        assertFalse(RubricStructureValidator.isValid(subDuplicatesOtherMain))
    }

    @Test
    fun rejects_blank_or_duplicate_custom_level_ids() {
        val blankLevel = validRubric.copy(
            levelMode = LevelMode.Custom(persistentListOf(CustomLevel("cl-1", "A", 80), CustomLevel(" ", "B", 0))),
        )
        val duplicateLevel = validRubric.copy(
            levelMode = LevelMode.Custom(persistentListOf(CustomLevel("cl-1", "A", 80), CustomLevel("cl-1", "B", 0))),
        )
        assertFalse(RubricStructureValidator.isValid(blankLevel))
        assertFalse(RubricStructureValidator.isValid(duplicateLevel))
    }
}
