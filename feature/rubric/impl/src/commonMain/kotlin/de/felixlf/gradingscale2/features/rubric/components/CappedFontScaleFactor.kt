package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.min

/**
 * sp sizes are multiplied by the font scale; multiplying them by this factor caps their effective growth at
 * [maxFontScale]. Only for text that cannot wrap usefully: inside fixed geometry, or a one-word title that would
 * otherwise break mid-word at 200 % (the same text is repeated, uncapped, elsewhere on the screen).
 */
@Composable
internal fun cappedFontScaleFactor(maxFontScale: Float): Float {
    val fontScale = LocalDensity.current.fontScale
    return min(fontScale, maxFontScale) / fontScale
}
