package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures.levels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LevelBoundsTest {

    @Test
    fun bounds_rawDesignRule() {
        val invalid = LevelBounds.of(levels(81, 85, 30, 0))
        assertEquals(listOf(LevelBounds(81, 100), LevelBounds(85, 80), LevelBounds(30, 84), LevelBounds(0, 29)), invalid)
        assertEquals(listOf(20, 0, 55, 30), invalid.map { it.width })
        assertEquals(listOf(false, true, false, false), invalid.map { it.isEmpty })

        assertEquals(listOf(LevelBounds(0, 100)), LevelBounds.of(levels(40)))
        assertEquals(listOf(LevelBounds(100, 100), LevelBounds(0, 99)), LevelBounds.of(levels(120, 0)))
        assertEquals(listOf(LevelBounds(0, 100)), LevelBounds.of(levels(0)))
        assertEquals(emptyList(), LevelBounds.of(levels()))
    }

    @Test
    fun width_boundaries() {
        assertEquals(1, LevelBounds(5, 5).width)
        assertFalse(LevelBounds(5, 5).isEmpty)
        assertEquals(0, LevelBounds(5, 4).width)
        assertTrue(LevelBounds(5, 4).isEmpty)
        assertEquals(0, LevelBounds(5, 2).width)
    }
}
