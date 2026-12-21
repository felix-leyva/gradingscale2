package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

/** From this font scale a trailing element beside wrapping text leaves the text a few letters per line. */
const val LARGE_FONT_SCALE = 1.5f

/**
 * True from 150 % font scale: layouts move trailing elements (a snackbar action, a row's "Add" or status) below their
 * text instead of beside it, so words never break in the middle.
 */
@Composable
fun isLargeFontScale(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
