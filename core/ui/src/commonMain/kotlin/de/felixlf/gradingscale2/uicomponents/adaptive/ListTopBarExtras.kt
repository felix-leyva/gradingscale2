package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier

/**
 * What the app adds to the title of every list. Not a parameter of the screens: the features would only pass it on.
 * It names no account, so that this module and the features stay free of that.
 */
@Immutable
class ListTopBarExtras(
    /** Stays at the top right, 48 dp high and wide. */
    val trailing: (@Composable () -> Unit)? = null,
    /** Below the title; it puts the modifier, which holds its margins, on what it draws, or draws nothing. */
    val notice: (@Composable (Modifier) -> Unit)? = null,
)
