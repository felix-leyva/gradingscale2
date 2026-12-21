package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import kotlinx.serialization.PolymorphicSerializer
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every route must be registered for the reflectionless targets (iOS, wasm); the JVM run checks the same module. */
class NavSavedStateConfigurationTest {
    private val serializer = PolymorphicSerializer(NavKey::class)

    private fun roundTrip(key: NavKey): NavKey =
        decodeFromSavedState(serializer, encodeToSavedState(serializer, key, navSavedStateConfiguration), navSavedStateConfiguration)

    @Test
    fun navSavedState_roundTripsClassRoutes() {
        assertEquals(ClassRoute("9b"), roundTrip(ClassRoute("9b")))
        assertEquals(AllStudentsRoute, roundTrip(AllStudentsRoute))
        assertEquals(Destinations.Classes, roundTrip(Destinations.Classes))
    }

    @Test
    fun navSavedState_existingRoutesStillRoundTrip() {
        assertEquals(EvaluationRoute("e1"), roundTrip(EvaluationRoute("e1")))
        assertEquals(Destinations.Rubrics, roundTrip(Destinations.Rubrics))
    }
}
