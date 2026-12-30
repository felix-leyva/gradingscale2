package de.felixlf.gradingscale2.uicomponents.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MAX_MARKS = 3

class CoachMarkCatalogTest {
    private val marks = CoachMarkScreen.entries.flatMap(::coachMarksOf)

    /** More than three is a lecture, which nobody reads at the first visit. */
    @Test
    fun everyScreen_hasOneToThreeMarks() = CoachMarkScreen.entries.forEach { screen ->
        val count = coachMarksOf(screen).size
        assertTrue(count in 1..MAX_MARKS, "$screen has $count")
    }

    /** A target without a mark is an element marked for nothing, and one with two marks explains itself twice. */
    @Test
    fun everyTarget_hasExactlyOneMark() = assertEquals(CoachMarkTarget.entries.toList(), marks.map { it.target }.sorted())

    @Test
    fun everyMark_hasItsOwnText() = assertEquals(marks.size, marks.map { it.text }.toSet().size)
}
