package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.window.core.layout.WindowSizeClass

internal enum class CriteriaTreeLayout {
    Phone,
    Desktop,
}

@Composable
internal fun currentCriteriaTreeLayout(): CriteriaTreeLayout {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return if (windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)) {
        CriteriaTreeLayout.Desktop
    } else {
        CriteriaTreeLayout.Phone
    }
}
