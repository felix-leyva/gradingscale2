package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/**
 * Serialization setup [AppNavStateCodec] stores the back stacks with. Non-JVM targets (iOS, wasm) have no reflection, so
 * every [NavKey] implementation must be registered explicitly.
 */
internal val navSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Destinations::class)
            subclass(CreateRubricRoute::class)
            subclass(EditRubricRoute::class)
            subclass(EvaluationListRoute::class)
            subclass(EvaluationRoute::class)
            subclass(GradeStudentRoute::class)
            subclass(ClassRoute::class)
            subclass(AllStudentsRoute::class)
        }
    }
}
