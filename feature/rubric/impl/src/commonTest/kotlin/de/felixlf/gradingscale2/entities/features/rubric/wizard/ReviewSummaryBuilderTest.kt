package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewSummaryBuilderTest {
    private val gradeLevels = Levels.forLevelMode(LevelMode.OnePerGrade, grundschule)

    @Test
    fun build_oralExamInGradeMode() {
        val summary = ReviewSummaryBuilder.build("Oral exam", "Spanish", "Grundschule", oralExam, gradeLevels, isGradeMode = true)
        assertEquals(ReviewSummary("Oral exam", "Spanish", "Grundschule", 3, 6, 6, customLevels = null), summary)
        assertFalse(summary.isNameMissing)
    }

    @Test
    fun build_blankSubjectNullAndZeroCriteria() {
        val summary = ReviewSummaryBuilder.build("", " ", "S", persistentListOf(), persistentListOf(), isGradeMode = false)
        assertNull(summary.subject)
        assertEquals(0, summary.mainCount)
        assertEquals(0, summary.leafCount)
        assertEquals(0, summary.levelCount)
        assertTrue(summary.isNameMissing)
        assertTrue(summary.customLevels.orEmpty().isEmpty() && summary.customLevels != null)
        assertNull(ReviewSummaryBuilder.build("", null, "S", oralExam, gradeLevels, isGradeMode = true).subject)
    }

    @Test
    fun build_customLevelsWithRanges() {
        val levels = Levels.forLevelMode(LevelMode.Custom(LevelsTestFixtures.levels(85, 60, 40, 0)), grundschule)
        val summary = ReviewSummaryBuilder.build("R", null, "S", oralExam, levels, isGradeMode = false)
        assertEquals<List<GradeScaleSummary.LevelLabel>?>(
            listOf(
                GradeScaleSummary.LevelLabel("Excellent", 85, 100),
                GradeScaleSummary.LevelLabel("Good", 60, 84),
                GradeScaleSummary.LevelLabel("Basic", 40, 59),
                GradeScaleSummary.LevelLabel("Not yet", 0, 39),
            ),
            summary.customLevels,
        )
        assertEquals(4, summary.levelCount)
    }
}
