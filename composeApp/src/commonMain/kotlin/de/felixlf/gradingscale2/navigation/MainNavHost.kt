package de.felixlf.gradingscale2.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.NavDisplay

/**
 * Shows Grades List, and above it the lit tab with its stack, so Back at every tab leads to Grades List and the list of
 * screens is never empty (NavDisplay crashes on that).
 *
 * The stacks of Rubrics and Classes are always composed, also while hidden: that keeps their screens alive. The other
 * tabs share one stack with Grades List and are dropped when they are left. They must be: the calculators read the scale
 * chosen in Grades List only when they are created.
 */
@Composable
internal fun MainNavHost(
    appNavController: AppNavController,
    modifier: Modifier = Modifier,
) {
    val state = appNavController.state
    val entryProvider = remember(appNavController) { navEntryProvider(appNavController) }

    val litTabWithoutStack = listOf(state.tab).filter { it != Destinations.GradeScaleList && state.stackOf(it) == null }
    val gradeScaleListEntries = rememberStackEntries(Destinations.GradeScaleList, litTabWithoutStack, entryProvider)
    val rubricsEntries = rememberStackEntries(Destinations.Rubrics, state.rubrics, entryProvider)
    val classesEntries = rememberStackEntries(Destinations.Classes, state.classes, entryProvider)

    NavDisplay(
        entries = gradeScaleListEntries + when (state.tab) {
            Destinations.Rubrics -> rubricsEntries
            Destinations.Classes -> classesEntries
            else -> emptyList()
        },
        modifier = modifier,
        onBack = appNavController::back,
        // No animations (AGENTS.md: desktop drag-resize freeze).
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        predictivePopTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
    )
}
