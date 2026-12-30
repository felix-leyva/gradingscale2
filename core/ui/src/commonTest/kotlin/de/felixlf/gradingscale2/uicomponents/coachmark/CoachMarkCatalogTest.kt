package de.felixlf.gradingscale2.uicomponents.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoachMarkCatalogTest {
    private val marks = CoachMarkScreen.entries.flatMap(::coachMarksOf)

    @Test
    fun everyScreen_hasMarks() = CoachMarkScreen.entries.forEach { screen ->
        assertTrue(coachMarksOf(screen).isNotEmpty(), "$screen")
    }

    /** A target without a mark is an element marked for nothing, and one with two marks explains itself twice. */
    @Test
    fun everyTarget_hasExactlyOneMark() = assertEquals(CoachMarkTarget.entries.toList(), marks.map { it.target }.sorted())

    @Test
    fun everyMark_hasItsOwnText() = assertEquals(marks.size, marks.map { it.text }.toSet().size)
}
