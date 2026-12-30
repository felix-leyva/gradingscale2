package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.navigation.allRoutes
import kotlin.test.Test
import kotlin.test.assertEquals

class CoachMarkScreenOfTest {
    /** Marks that no screen has could never be seen, and those of two screens would be seen with the first one. */
    @Test
    fun everyKindOfMarks_belongsToExactlyOneScreen() {
        val screens = (allRoutes + Destinations.entries + RubricPart.entries).mapNotNull(::coachMarkScreenOf)

        assertEquals(CoachMarkScreen.entries.toList(), screens.sorted())
    }
}
