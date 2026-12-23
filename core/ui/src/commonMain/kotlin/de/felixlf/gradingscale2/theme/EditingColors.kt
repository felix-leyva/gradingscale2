package de.felixlf.gradingscale2.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * "Something is being edited": title and second bar of rubric, new rubric and class. A role of its own, so the choice
 * colour is one value per theme, and no screen names it.
 */
@Immutable
data class EditingColors(
    val container: Color,
    val onContainer: Color,
    val selected: Color,
    val onSelected: Color,
)

/**
 * Always taken from the light scheme, also in the dark theme: the dark theme's own accent is light and would be a very
 * bright band, and the dark accent of both themes then says the same.
 */
internal fun ColorScheme.toEditingColors(): EditingColors = EditingColors(
    container = primary,
    onContainer = onPrimary,
    selected = primaryContainer,
    onSelected = onPrimaryContainer,
)
