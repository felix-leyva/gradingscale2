package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleStartEffect

/**
 * [onHidden] runs when the user stops seeing the route: another screen or tab takes its place, or the app goes to the
 * background. [onShown] runs when the route appears, for the first time or again.
 */
@Composable
internal fun OnRouteHidden(onHidden: () -> Unit, onShown: () -> Unit) {
    val currentOnHidden by rememberUpdatedState(onHidden)
    val currentOnShown by rememberUpdatedState(onShown)
    LifecycleStartEffect(Unit) {
        currentOnShown()
        onStopOrDispose { currentOnHidden() }
    }
}
