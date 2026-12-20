package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StudentCycleTest {
    private val ids = persistentListOf("s1", "s2", "s3", "s4")

    @Test
    fun neighbour_middle_movesOneStep() {
        assertEquals("s3", StudentCycle.neighbour(ids, "s2", step = 1))
        assertEquals("s1", StudentCycle.neighbour(ids, "s2", step = -1))
    }

    @Test
    fun neighbour_wrapsAtBothEnds() {
        assertEquals("s1", StudentCycle.neighbour(ids, "s4", step = 1))
        assertEquals("s4", StudentCycle.neighbour(ids, "s1", step = -1))
    }

    @Test
    fun neighbour_singleStudent_isItself() {
        assertEquals("s1", StudentCycle.neighbour(persistentListOf("s1"), "s1", step = 1))
        assertEquals("s1", StudentCycle.neighbour(persistentListOf("s1"), "s1", step = -1))
    }

    @Test
    fun neighbour_unknownCurrent_restartsAtTheEdge() {
        assertEquals("s1", StudentCycle.neighbour(ids, "gone", step = 1))
        assertEquals("s4", StudentCycle.neighbour(ids, "gone", step = -1))
    }

    @Test
    fun neighbour_noStudents_isNull() {
        assertNull(StudentCycle.neighbour(persistentListOf(), "s1", step = 1))
    }
}
