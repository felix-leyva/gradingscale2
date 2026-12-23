package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

/**
 * The whole place in the app as one value, so it is saved, restored and tested as one thing, and a later web history
 * can turn it into an address. Only the tabs that can be deep have a list; it holds the routes above the tab's own
 * screen, so an empty list means that screen.
 */
@Serializable
internal data class AppNavState(
    val tab: Destinations,
    @Serializable(with = PersistentListSerializer::class)
    val rubrics: PersistentList<NavKey>,
    @Serializable(with = PersistentListSerializer::class)
    val classes: PersistentList<NavKey>,
) {
    /** Null for a tab that has only its own screen. */
    fun stackOf(tab: Destinations): PersistentList<NavKey>? = when (tab) {
        Destinations.Rubrics -> rubrics

        Destinations.Classes -> classes

        Destinations.GradeScaleList,
        Destinations.GradeScaleCalculator,
        Destinations.WeightedGradeCalculator,
        Destinations.GradeImporter,
        -> null
    }

    /** Changes nothing for a tab without a stack. */
    fun withStack(tab: Destinations, stack: PersistentList<NavKey>): AppNavState = when (tab) {
        Destinations.Rubrics -> copy(rubrics = stack)

        Destinations.Classes -> copy(classes = stack)

        Destinations.GradeScaleList,
        Destinations.GradeScaleCalculator,
        Destinations.WeightedGradeCalculator,
        Destinations.GradeImporter,
        -> this
    }

    companion object {
        val Start = AppNavState(tab = Destinations.GradeScaleList, rubrics = persistentListOf(), classes = persistentListOf())
    }
}
