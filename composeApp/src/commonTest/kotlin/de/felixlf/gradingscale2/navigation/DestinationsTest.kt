package de.felixlf.gradingscale2.navigation

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class DestinationsTest {
    @Test
    fun importerIsTheLastTab() {
        assertEquals(
            listOf("GradeScaleList", "GradeScaleCalculator", "WeightedGradeCalculator", "Rubrics", "Classes", "GradeImporter"),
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

    /** The order of the first release, because Android's saved state stores the position. */
    @Test
    fun savedPositionsNeverChange() {
        assertEquals(
            listOf("GradeScaleList", "GradeScaleCalculator", "WeightedGradeCalculator", "GradeImporter", "Rubrics", "Classes"),
            SavedDestination.entries.map { it.name },
        )
    }

    @Test
    fun storedTypeNameIsTheOneOfOlderVersions() {
        @Suppress("OPT_IN_USAGE")
        assertEquals("de.felixlf.gradingscale2.navigation.Destinations", Destinations.serializer().descriptor.serialName)
    }
}
