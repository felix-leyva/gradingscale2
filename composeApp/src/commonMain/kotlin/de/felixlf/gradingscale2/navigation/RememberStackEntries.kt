package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator

/**
 * The screens of one stack: the [root] tab and the [routes] above it. A decorator clears a screen (ViewModel and saved
 * state) only when its route leaves the stack given here. So each stack needs its own decorators, and must stay composed
 * while it is hidden; then its screens keep everything.
 *
 * The key separates the saved state of the stacks. It is the name, because an enum counts by its position, which an app
 * update may change.
 */
@Composable
internal fun rememberStackEntries(
    root: Destinations,
    routes: List<NavKey>,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): List<NavEntry<NavKey>> = key(root.name) {
    rememberDecoratedNavEntries(
        backStack = listOf(root) + routes,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider,
    )
}
