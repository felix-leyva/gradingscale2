package de.felixlf.gradingscale2.feature.gradescales.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

fun interface GradeScalesScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        /** The sharing feature's window for a scale, passed in by the app; null shows nothing about sharing. */
        shareWindow: (@Composable (gradeScaleId: String, onDismiss: () -> Unit) -> Unit)?,
        /** A scale which the app asks to select, for example one just imported; [onScaleShown] says it was done. */
        scaleToShow: String?,
        onScaleShown: () -> Unit,
        /** Opens the settings of the app; null where the navigation rail has the button already. */
        onOpenSettings: (() -> Unit)?,
    )
}
