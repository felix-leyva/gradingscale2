package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/** Phone vs desktop is decided once per screen at the expanded breakpoint (840 dp), so every feature splits alike. */
enum class AdaptiveLayout {
    Phone,
    Desktop,
    ;

    companion object {
        private val DESKTOP_MIN: Dp = WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND.dp

        fun forContentWidth(contentWidth: Dp): AdaptiveLayout = if (contentWidth >= DESKTOP_MIN) Desktop else Phone
    }
}

/**
 * The content width beside the navigation, never BoxWithConstraints: the decision is per screen, not per container (no
 * subcomposition).
 */
@Composable
fun currentAdaptiveLayout(): AdaptiveLayout = AdaptiveLayout.forContentWidth(currentContentWidth())
