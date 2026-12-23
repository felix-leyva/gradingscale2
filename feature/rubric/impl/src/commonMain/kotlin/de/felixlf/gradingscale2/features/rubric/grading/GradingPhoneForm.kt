package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.window.core.layout.WindowSizeClass

/** At 320 dp and 130 % both header and result already need an extra line each, and hardly one criterion stays visible. */
private const val COMPACT_FONT_SCALE = 1.3f

/**
 * How much room header and result bar of the phone grading screen may take. In the compact forms only the name and the
 * result stay fixed; everything else scrolls with the criteria, which otherwise have no room at 200 % text.
 */
internal enum class GradingPhoneForm(val isCompact: Boolean) {
    Normal(isCompact = false),

    /** Large text in an upright window: the result may take a second line. */
    Compact(isCompact = true),

    /** A phone on its side or in split screen, at any text size: the result stays on one line where a usual grade fits. */
    CompactLow(isCompact = true),
}

/** The height is the window's, not the content's: bars around the content must not change the form at normal text. */
@Composable
internal fun currentGradingPhoneForm(): GradingPhoneForm {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return when {
        !windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND) -> GradingPhoneForm.CompactLow
        LocalDensity.current.fontScale >= COMPACT_FONT_SCALE -> GradingPhoneForm.Compact
        else -> GradingPhoneForm.Normal
    }
}
