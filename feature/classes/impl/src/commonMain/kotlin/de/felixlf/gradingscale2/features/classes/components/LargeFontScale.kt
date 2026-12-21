package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import de.felixlf.gradingscale2.uicomponents.adaptive.LARGE_FONT_SCALE

/** Circles (avatars, the "+" ring) grow with the text up to 150 %, then stop, so the row keeps room for the name. */
@Composable
internal fun cappedFontScaledSize(base: Dp): Dp = base * LocalDensity.current.fontScale.coerceIn(1f, LARGE_FONT_SCALE)
