package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.levels
import kotlin.test.Test
import kotlin.test.assertEquals

class LevelBarBuilderTest {

    private fun bar(vararg starts: Int) = LevelBarBuilder.build(LevelBounds.of(levels(*starts)))

    @Test
    fun bar_lowestFirst_skipsEmpty() {
        assertEquals(listOf(40, 20, 20, 21), bar(80, 60, 40, 0).map { it.widthPercent })
        assertEquals(listOf(4, 3, 2, 1), bar(80, 60, 40, 0).map { it.number })
        assertEquals(listOf(3, 2, 1, 0), bar(80, 60, 40, 0).map { it.rampIndex })
        assertEquals(listOf(23, 27, 31, 20), bar(81, 50, 23, 0).map { it.widthPercent })
        assertEquals(listOf(23, 27, 20, 31), bar(70, 50, 23, 0).map { it.widthPercent })

        val invalid = bar(81, 85, 30, 0)
        assertEquals(listOf(30, 55, 20), invalid.map { it.widthPercent })
        assertEquals(listOf(4, 3, 1), invalid.map { it.number })
        assertEquals(listOf(3, 2, 0), invalid.map { it.rampIndex })

        assertEquals(emptyList(), bar())
        assertEquals(listOf(LevelBarSegment(rampIndex = 0, number = 1, widthPercent = 101)), bar(0))
    }
}
