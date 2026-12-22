package de.felixlf.gradingscale2

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Application-level state holder that every navigation destination can read. It provides the scope that shared
 * element transitions between destinations need.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Stable
class AppState(
    val sharedTransitionScope: SharedTransitionScope,
)

@OptIn(ExperimentalSharedTransitionApi::class)
internal val LocalAppState = staticCompositionLocalOf<AppState> {
    error("No AppState provided. Ensure rememberScaffoldState is called inside App() or a LocalAppState provider.")
}
