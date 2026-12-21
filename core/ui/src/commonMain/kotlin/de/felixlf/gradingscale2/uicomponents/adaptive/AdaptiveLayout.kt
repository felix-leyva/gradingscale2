package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.window.core.layout.WindowSizeClass

/** Phone vs desktop is decided once per screen at the expanded breakpoint (840 dp), so every feature splits alike. */
enum class AdaptiveLayout {
    Phone,
    Desktop,
}

/** Window size class, never BoxWithConstraints: the decision is per window, not per container (no subcomposition). */
@Composable
fun currentAdaptiveLayout(): AdaptiveLayout {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return if (windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)) {
        AdaptiveLayout.Desktop
    } else {
        AdaptiveLayout.Phone
    }
}
