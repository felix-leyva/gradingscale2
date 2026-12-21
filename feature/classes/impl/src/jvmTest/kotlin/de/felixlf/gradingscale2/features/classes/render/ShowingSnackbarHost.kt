package de.felixlf.gradingscale2.features.classes.render

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost

/** The real app snackbar host with one Undo snackbar already showing (the renderer's warm-up frames settle it). */
@Composable
internal fun ShowingSnackbarHost(layout: AdaptiveLayout, message: String, actionLabel: String, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    LaunchedEffect(message) { hostState.showSnackbar(message, actionLabel, duration = SnackbarDuration.Indefinite) }
    AppSnackbarHost(layout = layout, snackbarHostState = hostState, modifier = modifier)
}
