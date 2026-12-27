package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * The whole place in the app as one value, so it is saved, restored and tested as one thing, and a later web history
 * can turn it into an address. [part] is the part of [Destinations.RubricsAndClasses] that was used last, also while
 * another [tab] is lit. Each part has the list of the routes above its own list screen; empty means that screen.
 *
 * No field has a default: with one, a text of an older version would come back for some places and not for others.
 */
@Serializable
internal data class AppNavState(
    val tab: Destinations,
    val part: RubricPart,
    @Serializable(with = PersistentListSerializer::class)
    val evaluations: PersistentList<NavKey>,
    @Serializable(with = PersistentListSerializer::class)
    val rubrics: PersistentList<NavKey>,
    @Serializable(with = PersistentListSerializer::class)
    val classes: PersistentList<NavKey>,
    /** Where the teacher is in Import, which is dropped when left. */
    val importPlace: ImportPlace,
) {
    fun stackOf(part: RubricPart): PersistentList<NavKey> = when (part) {
        RubricPart.Evaluations -> evaluations
        RubricPart.Rubrics -> rubrics
        RubricPart.Classes -> classes
    }

    fun withStack(part: RubricPart, stack: PersistentList<NavKey>): AppNavState = when (part) {
        RubricPart.Evaluations -> copy(evaluations = stack)
        RubricPart.Rubrics -> copy(rubrics = stack)
        RubricPart.Classes -> copy(classes = stack)
    }

    companion object {
        val Start = AppNavState(
            tab = Destinations.GradeScaleList,
            part = RubricPart.Evaluations,
            evaluations = persistentListOf(),
            rubrics = persistentListOf(),
            classes = persistentListOf(),
            importPlace = ImportPlace(ImportPart.GradeScales, country = null),
        )
    }
}
