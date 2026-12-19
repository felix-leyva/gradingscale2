package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.GradeScaleSummary.LevelLabel
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradeScaleSummaryBuilderTest {
    private fun scale(vararg percentages: Double) = GradeScale(
        id = "s",
        gradeScaleName = "S",
        totalPoints = 100.0,
        grades = percentages.mapIndexed { index, percentage ->
            Grade(namedGrade = "${index + 1}", percentage = percentage, idOfGradeScale = "s", nameOfScale = "S", uuid = "s-$index")
        }.toPersistentList(),
    )

    @Test
    fun build_grundschule() {
        val summary = GradeScaleSummaryBuilder.build(LevelsTestFixtures.grundschule)
        assertEquals(GradeScaleSummary(6, LevelLabel("1", 92, 100), LevelLabel("6", 0, 22), isManyGrades = false), summary)
    }

    @Test
    fun build_niedersachsenRoundsHalfUp() {
        val summary = GradeScaleSummaryBuilder.build(scale(0.875, 0.75, 0.625, 0.5, 0.25, 0.0))
        assertEquals(LevelLabel("6", 0, 24), summary.worst)
        assertEquals(LevelLabel("1", 88, 100), summary.best)
    }

    @Test
    fun build_manyGradesThreshold() {
        assertFalse(GradeScaleSummaryBuilder.build(LevelsTestFixtures.sevenGrades).isManyGrades)
        assertTrue(GradeScaleSummaryBuilder.build(scale(0.9, 0.8, 0.7, 0.6, 0.5, 0.4, 0.3, 0.0)).isManyGrades)
    }

    @Test
    fun build_kmk() {
        val summary = GradeScaleSummaryBuilder.build(LevelsTestFixtures.kmk)
        assertEquals(16, summary.gradeCount)
        assertEquals(LevelLabel("15 (1+)", 95, 100), summary.best)
        assertEquals(LevelLabel("0 (6)", 0, 19), summary.worst)
        assertTrue(summary.isManyGrades)
    }

    @Test
    fun build_singleAndEmpty() {
        val single = GradeScaleSummaryBuilder.build(scale(0.0))
        assertEquals(LevelLabel("1", 0, 100), single.best)
        assertEquals(single.best, single.worst)
        val empty = GradeScaleSummaryBuilder.build(
            GradeScale(id = "e", gradeScaleName = "E", totalPoints = 100.0, grades = persistentListOf()),
        )
        assertEquals(0, empty.gradeCount)
        assertNull(empty.best)
        assertNull(empty.worst)
    }
}
