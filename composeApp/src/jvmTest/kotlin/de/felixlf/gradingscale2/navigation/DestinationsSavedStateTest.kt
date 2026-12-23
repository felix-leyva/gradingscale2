package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import androidx.savedstate.write
import kotlinx.serialization.PolymorphicSerializer
import kotlin.test.Test
import kotlin.test.assertEquals

/** With the real saved state format, which stores an enum as its position (the JSON tests cannot show that). */
class DestinationsSavedStateTest {
    private val serializer = PolymorphicSerializer(NavKey::class)

    @Test
    fun `Every tab comes back as itself`() = Destinations.entries.forEach { destination ->
        val saved = encodeToSavedState(serializer, destination, navSavedStateConfiguration)
        assertEquals(destination, decodeFromSavedState(serializer, saved, navSavedStateConfiguration))
    }

    @Test
    fun `State saved before the importer moved opens the same tab`() {
        val oldPositions = mapOf(3 to Destinations.GradeImporter, 4 to Destinations.Rubrics, 5 to Destinations.Classes)
        oldPositions.forEach { (position, destination) ->
            val saved = encodeToSavedState(serializer, Destinations.GradeScaleList, navSavedStateConfiguration)
            saved.write { putInt("value", position) }
            assertEquals(destination, decodeFromSavedState(serializer, saved, navSavedStateConfiguration))
        }
    }
}
