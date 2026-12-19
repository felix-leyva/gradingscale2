package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.customLevels
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.germanLevels
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.gradeScaleOf
import kotlin.test.Test
import kotlin.test.assertEquals

class DescriptorLevelColumnTest {

    @Test
    fun from_gradeLevel_usesNameAsBadgeAndNoRamp() {
        assertEquals(
            DescriptorLevelColumn(levelKey = "de-2", name = "2", badge = "2", rampIndex = null, startPercent = 81, endPercent = 91),
            DescriptorLevelColumn.from(germanLevels[1], index = 1),
        )
    }

    @Test
    fun from_customLevel_usesOneBasedPositionAndRampIndex() {
        val level = RubricLevel(key = "good", name = "Good", startPercent = 0.65, endPercent = 0.84)

        assertEquals(
            DescriptorLevelColumn(levelKey = "good", name = "Good", badge = "3", rampIndex = 2, startPercent = 65, endPercent = 84),
            DescriptorLevelColumn.from(level, index = 2),
        )
    }

    @Test
    fun from_roundsToWholePercents() {
        val boundaries = RubricLevel(key = "all", name = "All", startPercent = 0.0, endPercent = 1.0)
        assertEquals(0, DescriptorLevelColumn.from(boundaries, 0).startPercent)
        assertEquals(100, DescriptorLevelColumn.from(boundaries, 0).endPercent)

        val custom = customLevels.mapIndexed { index, level -> DescriptorLevelColumn.from(level, index) }
        assertEquals(0.33999999999999997, customLevels[1].endPercent)
        assertEquals(0.27999999999999997, customLevels[2].endPercent)
        assertEquals(listOf(35, 29, 0), custom.map { it.startPercent })
        assertEquals(listOf(100, 34, 28), custom.map { it.endPercent })

        assertEquals(listOf(92, 81, 67, 50, 30, 0), germanLevels.mapIndexed { i, l -> DescriptorLevelColumn.from(l, i).startPercent })
        assertEquals(listOf(100, 91, 80, 66, 49, 29), germanLevels.mapIndexed { i, l -> DescriptorLevelColumn.from(l, i).endPercent })
    }

    @Test
    fun from_onePercentWideBand_keepsTouchingEnds() {
        val narrow = Levels.forGradeScale(gradeScaleOf(id = "narrow", percentagesByName = mapOf("A" to 0.51, "B" to 0.5, "C" to 0.0)))

        val columns = narrow.mapIndexed { index, level -> DescriptorLevelColumn.from(level, index) }

        assertEquals(listOf(51, 50, 0), columns.map { it.startPercent })
        assertEquals(listOf(100, 50, 49), columns.map { it.endPercent })
        assertEquals(listOf("A", "B", "C"), columns.map { it.badge })
    }
}
