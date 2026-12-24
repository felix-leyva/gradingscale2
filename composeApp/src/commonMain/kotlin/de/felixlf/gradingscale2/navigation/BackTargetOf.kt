package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.uicomponents.adaptive.BackTarget
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalBackTarget

/** Where Back on [route] leads; null when the screen needs no help to say it. The topmost of equal routes is on screen. */
internal fun backTargetOf(route: NavKey, stack: List<NavKey>): BackTarget? =
    when (stack.getOrNull(stack.lastIndexOf(route) - 1)) {
        is EvaluationListRoute -> BackTarget.Evaluations
        is EvaluationRoute -> BackTarget.Evaluation
        Destinations.Classes -> BackTarget.Classes
        is ClassRoute -> BackTarget.Class
        else -> null
    }

/** For the screens that can be opened from more than one place, so that their arrow says its real target. */
@Composable
internal fun WithBackTarget(route: NavKey, appNavController: AppNavController, content: @Composable () -> Unit) {
    val state = appNavController.state
    val litStack = listOf(state.tab) + state.stackOf(state.tab).orEmpty()
    CompositionLocalProvider(LocalBackTarget provides backTargetOf(route, litStack), content = content)
}
