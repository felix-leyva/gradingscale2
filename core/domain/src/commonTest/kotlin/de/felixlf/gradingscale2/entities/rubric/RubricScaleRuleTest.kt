package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.grundschule
import de.felixlf.gradingscale2.entities.rubric.ShippedScaleFixtures.levels
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricScaleRuleTest {
    private fun belongs(vararg entries: Descriptor, levelMode: LevelMode = LevelMode.OnePerGrade, scale: GradeScale = grundschule) =
        RubricScaleRule.belongsTo(
            Rubric(
                id = "r1",
                name = "Oral exam",
                gradeScaleId = scale.id,
                levelMode = levelMode,
                criteria = persistentListOf(
                    Criterion("main", "Main", 0.5, persistentListOf(Criterion("sub", "Sub", 1.0))),
                    Criterion("leaf", "Leaf", 0.5),
                ),
                descriptors = entries.toList().toPersistentList(),
            ),
            scale,
        )

    private fun entry(levelKey: String, text: String, criterionId: String = "leaf") = Descriptor("r1", criterionId, levelKey, text)

    @Test
    fun textsOnOtherGradesOnly_isAnotherScale() {
        assertFalse(belongs(entry("old-1", "Top")))
        assertFalse(belongs(entry("old-1", ""), entry("old-2", "Good", criterionId = "sub")))
    }

    @Test
    fun oneEntryOnAGradeOfTheScale_isEnough() {
        assertTrue(belongs(entry("old-1", "Top"), entry("grundschule-6", "Low")))
        assertTrue(belongs(entry("old-1", "Top"), entry("grundschule-2", " ", criterionId = "sub")), "a cleared copy")
    }

    @Test
    fun nothingWritten_nothingToLose() {
        assertTrue(belongs())
        assertTrue(belongs(entry("old-1", " "), entry("old-2", "")))
    }

    @Test
    fun mainCriterionWithSubs_doesNotCount() {
        assertTrue(belongs(entry("old-1", "Stale", criterionId = "main")))
        assertFalse(belongs(entry("old-1", "Top"), entry("grundschule-1", "Stale", criterionId = "main")))
    }

    @Test
    fun customLevelsAndScaleWithoutGrades_alwaysBelong() {
        assertTrue(belongs(entry("id1", "Top"), levelMode = LevelMode.Custom(levels(80, 0))))
        assertTrue(belongs(entry("old-1", "Top"), scale = grundschule.copy(grades = persistentListOf())))
    }
}
