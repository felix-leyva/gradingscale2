package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * The check dropUnlessResumed makes, for taps that carry an argument (dropUnlessResumed only wraps parameterless
 * lambdas; MainNavHost's onOpenRubric precedent). Navigation callbacks that answer async UIModel events stay unguarded.
 */
@Composable
internal fun rememberIsResumed(): () -> Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return remember(lifecycle) { { lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) } }
}
