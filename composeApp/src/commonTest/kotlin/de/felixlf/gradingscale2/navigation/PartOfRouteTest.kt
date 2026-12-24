package de.felixlf.gradingscale2.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class PartOfRouteTest {
    /** All registered routes (AppNavStateCodecTest checks that): a route without a part could not be opened. */
    @Test
    fun everyRoute_hasItsPart() {
        val ownerByRoute = mapOf(
            "CreateRubricRoute" to RubricPart.Rubrics,
            "EditRubricRoute" to RubricPart.Rubrics,
            "EvaluationRoute" to RubricPart.Evaluations,
            "GradeStudentRoute" to RubricPart.Evaluations,
            "ClassRoute" to RubricPart.Classes,
            "AllStudentsRoute" to RubricPart.Classes,
        )
        assertEquals(ownerByRoute, allRoutes.associate { checkNotNull(it::class.simpleName) to partOf(it) })
    }

    @Test
    fun tabsAndParts_belongToNone() {
        (Destinations.entries + RubricPart.entries).forEach { assertEquals(null, partOf(it), it.toString()) }
    }
}
