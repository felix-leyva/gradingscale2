package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

/**
 * Container of the navigation back stack.
 */
interface AppNavController {
    val backStack: NavBackStack<NavKey>

    /** The destination currently on top of the back stack. */
    val current: NavKey?

    /**
     * Switches between top-level destinations. The start destination always stays at the root of the stack, so pressing
     * back from any tab returns to it and a second back press leaves the app.
     */
    fun navigateTopLevel(destination: Destinations)

    /**
     * Pushes a non-top-level destination (wizard, editor) above the current tab. A second push of the [current] one is
     * ignored: two taps in the same frame both arrive before the screen is left.
     */
    fun push(destination: NavKey)

    /** Pops one key but never empties the stack: NavDisplay crashes on an empty back stack. */
    fun pop()

    /**
     * Replaces the top key in one Snapshot.withMutableSnapshot so NavDisplay never observes the intermediate stack
     * (wizard → editor after saving).
     */
    fun replaceTop(destination: NavKey)
}

@Composable
internal fun rememberAppNavController(backStack: NavBackStack<NavKey>): AppNavController =
    remember(backStack) { AppNavControllerImpl(backStack) }

internal class AppNavControllerImpl(
    override val backStack: NavBackStack<NavKey>,
) : AppNavController {
    override val current: NavKey? get() = backStack.lastOrNull()

    override fun navigateTopLevel(destination: Destinations) {
        if (current == destination) return
        // Atomic and never empty: NavDisplay observes every intermediate state of the list and crashes on an empty
        // back stack, so the start destination must stay in place while switching.
        Snapshot.withMutableSnapshot {
            backStack.retainAll { it == Destinations.GradeScaleList }
            if (backStack.isEmpty()) {
                backStack.add(Destinations.GradeScaleList)
            }
            if (destination != Destinations.GradeScaleList) {
                backStack.add(destination)
            }
        }
    }

    override fun push(destination: NavKey) {
        if (current != destination) backStack.add(destination)
    }

    override fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    override fun replaceTop(destination: NavKey) {
        Snapshot.withMutableSnapshot {
            if (backStack.isEmpty()) {
                backStack.add(destination)
            } else {
                backStack[backStack.lastIndex] = destination
            }
        }
    }
}
