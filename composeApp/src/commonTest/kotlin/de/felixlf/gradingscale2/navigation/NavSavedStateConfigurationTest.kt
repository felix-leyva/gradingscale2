package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every route must be registered for the reflectionless targets (iOS, wasm). JSON checks the same serializers module
 * without SavedState's platform backing, which is `android.os.Bundle` and unavailable in Android host tests.
 */
class NavSavedStateConfigurationTest {
    private val serializer = PolymorphicSerializer(NavKey::class)

    /** Array polymorphism, because an enum cannot carry a JSON class discriminator. */
    private val json = Json {
        serializersModule = navSavedStateConfiguration.serializersModule
        useArrayPolymorphism = true
    }

    private fun roundTrip(key: NavKey): NavKey = json.decodeFromString(serializer, json.encodeToString(serializer, key))

    @Test
    fun navSavedState_roundTripsClassRoutes() {
        assertEquals(ClassRoute("9b"), roundTrip(ClassRoute("9b")))
        assertEquals(AllStudentsRoute, roundTrip(AllStudentsRoute))
        assertEquals(RubricPart.Classes, roundTrip(RubricPart.Classes))
    }

    @Test
    fun navSavedState_existingRoutesStillRoundTrip() {
        assertEquals(EvaluationRoute("e1"), roundTrip(EvaluationRoute("e1")))
        assertEquals(Destinations.RubricsAndClasses, roundTrip(Destinations.RubricsAndClasses))
    }
}
