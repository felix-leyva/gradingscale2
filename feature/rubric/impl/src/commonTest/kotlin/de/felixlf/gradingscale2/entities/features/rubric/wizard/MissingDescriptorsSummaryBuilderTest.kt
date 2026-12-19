package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.gradeKey
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MissingDescriptorsSummaryBuilderTest {
    private val gradeLevels = Levels.forLevelMode(LevelMode.OnePerGrade, grundschule)

    private fun cells(vararg cells: Pair<String, Int>) = cells.map { (leaf, grade) ->
        DescriptorCell(
            leaf,
            gradeKey(grade),
        )
    }.toImmutableList()

    @Test
    fun build_twoEmptyInOneCriterionNamesTheGrades() {
        val summary = MissingDescriptorsSummaryBuilder.build(cells("structure" to 5, "structure" to 6), oralExam, gradeLevels)
        assertEquals(2, summary.totalEmpty)
        assertEquals(listOf(MissingDescriptorsSummary.Entry("Sentence structure", persistentListOf("5", "6"), 2)), summary.entries)
        assertEquals(0, summary.moreCriteriaCount)
        assertTrue(summary.isGradeMode)
    }

    @Test
    fun build_fourEmptyInOneCriterionCountOnly() {
        val summary = MissingDescriptorsSummaryBuilder.build(
            cells("exec" to 1, "exec" to 2, "exec" to 3, "exec" to 4),
            oralExam,
            gradeLevels,
        )
        val entry = summary.entries.single()
        assertNull(entry.emptyLevelLabels)
        assertEquals(4, entry.emptyCount)
    }

    @Test
    fun build_threeEmptyStillNamed() {
        val summary = MissingDescriptorsSummaryBuilder.build(cells("exec" to 1, "exec" to 2, "exec" to 3), oralExam, gradeLevels)
        assertEquals(persistentListOf("1", "2", "3"), summary.entries.single().emptyLevelLabels)
    }

    @Test
    fun build_moreThanThreeCriteriaTruncatesInRubricOrder() {
        val input = cells("exec" to 1, "conj" to 2, "range" to 3, "structure" to 4, "choice" to 5)
        val summary = MissingDescriptorsSummaryBuilder.build(input, oralExam, gradeLevels)
        assertEquals(listOf("Range", "Word choice", "Conjugation"), summary.entries.map { it.criterionName })
        assertEquals(2, summary.moreCriteriaCount)
        assertEquals(5, summary.totalEmpty)
    }

    @Test
    fun build_exactlyThreeCriteriaHasNoMore() {
        val summary = MissingDescriptorsSummaryBuilder.build(cells("exec" to 1, "conj" to 2, "range" to 3), oralExam, gradeLevels)
        assertEquals(3, summary.entries.size)
        assertEquals(0, summary.moreCriteriaCount)
    }

    @Test
    fun build_customModeUsesLevelNames() {
        val custom = LevelsTestFixtures.levels(85, 60, 40, 0)
        val levels = Levels.forLevelMode(LevelMode.Custom(custom), grundschule)
        val input = persistentListOf(DescriptorCell("exec", custom[1].id))
        val summary = MissingDescriptorsSummaryBuilder.build(input, oralExam, levels)
        assertEquals(persistentListOf("Good"), summary.entries.single().emptyLevelLabels)
        assertFalse(summary.isGradeMode)
    }

    @Test
    fun build_noLevelsIsNotGradeMode() {
        val summary = MissingDescriptorsSummaryBuilder.build(persistentListOf(), oralExam, persistentListOf())
        assertFalse(summary.isGradeMode)
        assertTrue(summary.entries.isEmpty())
    }
}
