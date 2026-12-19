package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.grundschule
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.levels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradePreviewRowsBuilderTest {

    private val gradeLevels = Levels.forGradeScale(grundschule)

    private fun preview(vararg starts: Int, mode: LevelModeChoice = LevelModeChoice.Custom) =
        levels(*starts).let { list -> GradePreviewRowsBuilder.build(gradeLevels, mode, list, LevelBounds.of(list)) }

    @Test
    fun preview_split_marksOnlyTheSplitGrade() {
        val rows = preview(70, 50, 23, 0)

        assertEquals(listOf("1", "2", "3", "4", "5", "6"), rows.map { it.gradeName })
        assertEquals(listOf(92, 81, 67, 50, 23, 0), rows.map { it.startPercent })
        assertEquals(listOf(100, 91, 80, 66, 49, 22), rows.map { it.endPercent })
        assertEquals(
            listOf(
                listOf("Excellent"),
                listOf("Excellent"),
                listOf("Excellent", "Good"),
                listOf("Good"),
                listOf("Basic"),
                listOf("Not yet"),
            ),
            rows.map { it.levelNames },
        )
        assertEquals(listOf(false, false, true, false, false, false), rows.map { it.isSplit })
        assertEquals(listOf(0, 0, 0, 1, 2, 3), rows.map { it.firstRampIndex })
        assertTrue(rows.none { it.isOwnLevel || it.isUncovered })
    }

    @Test
    fun preview_invalid_skipsEmptyLevel() {
        val rows = preview(81, 85, 30, 0)

        assertEquals(listOf("Excellent", "Basic"), rows[1].levelNames)
        assertEquals(listOf("Basic", "Not yet"), rows[4].levelNames)
        assertEquals(0, rows[1].firstRampIndex)
        assertEquals(2, rows[4].firstRampIndex)
        assertEquals(listOf("Excellent"), rows[0].levelNames)
    }

    @Test
    fun preview_touchingBoundsCountAsOverlap() {
        // Level 1 starts at 91 = grade 2's end; level 2 ends at 90.
        val rows = preview(91, 0)

        assertEquals(listOf("Excellent", "Good"), rows[1].levelNames)
        assertEquals(listOf("Excellent"), rows[0].levelNames)
        assertEquals(listOf("Good"), rows[2].levelNames)
    }

    @Test
    fun preview_uncoveredAndGradeMode() {
        val empty = preview()
        assertTrue(empty.all { it.isUncovered })
        assertTrue(empty.all { it.firstRampIndex == null })
        assertFalse(empty.first().isSplit)

        val gradeMode = preview(70, 50, 23, 0, mode = LevelModeChoice.OnePerGrade)
        assertTrue(gradeMode.all { it.isOwnLevel })
        assertTrue(gradeMode.none { it.isUncovered || it.isSplit })
        assertTrue(gradeMode.all { it.levelNames.isEmpty() })
        assertNull(gradeMode.first().firstRampIndex)
        assertEquals(listOf(92, 81, 67, 50, 23, 0), gradeMode.map { it.startPercent })
        assertEquals("1", gradeMode.first().gradeName)
    }
}
