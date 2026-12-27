package de.felixlf.gradingscale2.feature.importer.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

fun interface ImporterScreenEntry {
    /**
     * [place] and [onPlaceChange] are used only where sharing is available; without it the screen is the plain list of
     * the public grade scales.
     */
    @Composable
    operator fun invoke(modifier: Modifier, place: ImportPlace, onPlaceChange: (ImportPlace) -> Unit)
}
