package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.grundschule
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.kmk
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.sep
import kotlin.test.Test
import kotlin.test.assertEquals

class GradeLevelRowsBuilderTest {

    @Test
    fun gradeRows_rangesAndBadges() {
        val grundschuleRows = GradeLevelRowsBuilder.build(Levels.forGradeScale(grundschule))
        assertEquals(listOf(92, 81, 67, 50, 23, 0), grundschuleRows.map { it.startPercent })
        assertEquals(listOf(100, 91, 80, 66, 49, 22), grundschuleRows.map { it.endPercent })
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), grundschuleRows.map { it.badge })
        assertEquals("grundschule-1", grundschuleRows.first().key)
        assertEquals("1", grundschuleRows.first().name)

        val kmkRows = GradeLevelRowsBuilder.build(Levels.forGradeScale(kmk))
        assertEquals((15 downTo 0).map { "$it" }, kmkRows.map { it.badge })
        assertEquals("15 (1+)", kmkRows.first().name)

        val sepRows = GradeLevelRowsBuilder.build(Levels.forGradeScale(sep))
        assertEquals((10 downTo 1).map { "$it" }, sepRows.map { it.badge })
        assertEquals("10 - X (Name)", sepRows.first().name)
        assertEquals(100, sepRows.first().startPercent)
        assertEquals(100, sepRows.first().endPercent)
    }
}
