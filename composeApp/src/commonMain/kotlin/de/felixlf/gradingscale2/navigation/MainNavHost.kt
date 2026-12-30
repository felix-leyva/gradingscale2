package de.felixlf.gradingscale2.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.NavDisplay
import org.koin.compose.koinInject

/**
 * Shows Grades List, and above it the lit tab or the lit part with its stack, so Back at every root leads to Grades List
 * and the list of screens is never empty (NavDisplay crashes on that).
 *
 * The stacks of all three parts are always composed, also while hidden: that keeps their screens alive. The other tabs
 * share one stack with Grades List and are dropped when they are left. They must be: the calculators read the scale chosen
 * in Grades List only when they are created.
 *
 * [onOpenSettings] has to stay the same instance, or every screen is built again.
 */
@Composable
internal fun MainNavHost(
    appNavController: AppNavController,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = appNavController.state
    val snackbarHostState = koinInject<SnackbarHostState>()
    val scope = rememberCoroutineScope()
    val importedCopies = remember(appNavController) { ImportedCopies(appNavController, snackbarHostState, scope) }
    val entryProvider = remember(appNavController, onOpenSettings) {
        navEntryProvider(appNavController, importedCopies, onOpenSettings)
    }

    val litTabWithScreen = listOf(state.tab) - setOf(Destinations.GradeScaleList, Destinations.RubricsAndClasses)
    val gradeScaleListEntries = rememberStackEntries(Destinations.GradeScaleList, litTabWithScreen, entryProvider)
    val partEntries = RubricPart.entries.associateWith { rememberStackEntries(it, state.stackOf(it), entryProvider) }

    NavDisplay(
        entries = if (state.tab == Destinations.RubricsAndClasses) {
            gradeScaleListEntries + partEntries.getValue(state.part)
        } else {
            gradeScaleListEntries
        },
        modifier = modifier,
        onBack = appNavController::back,
        // No animations (AGENTS.md: desktop drag-resize freeze).
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        predictivePopTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
    )
}
