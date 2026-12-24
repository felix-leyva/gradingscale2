package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.window.core.layout.WindowSizeClass

/** At 320 dp and 130 % header and result of grading already need an extra line each, and hardly one criterion is visible. */
private const val COMPACT_FONT_SCALE = 1.3f

/**
 * How much room the fixed header and footer of a phone screen may take, for grading and for the students of an evaluation.
 * In the compact forms only the name and the result or the button stay fixed; everything else scrolls with the list,
 * which otherwise has no room at 200 % text.
 */
internal enum class PhoneForm(val isCompact: Boolean) {
    Normal(isCompact = false),

    /** Large text in an upright window: the footer may take a second line. */
    Compact(isCompact = true),

    /** A phone on its side or in split screen, at any text size: the footer stays on one line where a usual grade fits. */
    CompactLow(isCompact = true),
}

/** The height is the window's, not the content's: bars around the content must not change the form at normal text. */
@Composable
internal fun currentPhoneForm(): PhoneForm {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    return when {
        !windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND) -> PhoneForm.CompactLow
        LocalDensity.current.fontScale >= COMPACT_FONT_SCALE -> PhoneForm.Compact
        else -> PhoneForm.Normal
    }
}
