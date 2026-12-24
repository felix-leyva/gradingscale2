package de.felixlf.gradingscale2.navigation

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class DestinationsTest {
    @Test
    fun importerIsTheLastTab() {
        assertEquals(
            listOf("GradeScaleList", "GradeScaleCalculator", "WeightedGradeCalculator", "RubricsAndClasses", "GradeImporter"),
            Destinations.entries.map { it.name },
        )
    }

    @Test
    fun everyTabIsStoredByItsOwnName() {
        Destinations.entries.forEach { destination ->
            val stored = Json.encodeToString(Destinations.serializer(), destination)
            assertEquals("\"${destination.name}\"", stored)
            assertEquals(destination, Json.decodeFromString(Destinations.serializer(), stored))
        }
    }

    /** A part and a tab with one name would share the key their screens are saved with. */
    @Test
    fun noTabHasTheNameOfAPart() {
        assertEquals(emptySet(), Destinations.entries.map { it.name }.toSet() intersect RubricPart.entries.map { it.name }.toSet())
    }

    @Test
    fun partsInBarOrder() = assertEquals(listOf("Evaluations", "Rubrics", "Classes"), RubricPart.entries.map { it.name })
}
