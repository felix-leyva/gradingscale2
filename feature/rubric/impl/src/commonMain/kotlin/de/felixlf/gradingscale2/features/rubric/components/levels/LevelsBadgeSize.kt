package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * Badge text is sized in sp, so at a large font scale a fixed 28/32 dp badge would clip "1" or "15". The badge grows
 * with the font scale instead (never shrinks), keeping the design proportions.
 */
@Composable
internal fun fontScaledSize(base: Dp): Dp = base * LocalDensity.current.fontScale.coerceAtLeast(1f)
