package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/**
 * Phone vs desktop is decided once per screen, so every feature splits alike: desktop from the expanded breakpoint (840 dp),
 * but never in a window lower than 480 dp. That is a phone on its side, however wide: the tables of the desktop layout
 * would show one row or none there.
 */
enum class AdaptiveLayout {
    Phone,
    Desktop,
    ;

    companion object {
        private val DESKTOP_MIN_WIDTH: Dp = WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND.dp

        private val DESKTOP_MIN_HEIGHT: Dp = WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND.dp

        /** The width beside the navigation, but the height of the window: bars around the content must not change the layout. */
        fun of(contentWidth: Dp, windowHeight: Dp): AdaptiveLayout =
            if (contentWidth >= DESKTOP_MIN_WIDTH && windowHeight >= DESKTOP_MIN_HEIGHT) Desktop else Phone
    }
}

/**
 * The content width beside the navigation, never BoxWithConstraints: the decision is per screen, not per container (no
 * subcomposition).
 */
@Composable
fun currentAdaptiveLayout(): AdaptiveLayout = AdaptiveLayout.of(currentContentWidth(), currentWindowHeight())
