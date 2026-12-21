package de.felixlf.gradingscale2.uicomponents.rubric

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * Text inside badges and number columns is sized in sp, so at a large font scale a fixed dp box would clip "1" or
 * "15". The box grows with the font scale instead (never shrinks), keeping the design proportions.
 */
@Composable
fun fontScaledSize(base: Dp): Dp = base * LocalDensity.current.fontScale.coerceAtLeast(1f)
