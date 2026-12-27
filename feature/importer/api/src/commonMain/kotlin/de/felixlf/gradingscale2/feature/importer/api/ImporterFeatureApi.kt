package de.felixlf.gradingscale2.feature.importer.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

fun interface ImporterScreenEntry {
    /**
     * All but [modifier] is used only where sharing is available; without it the screen is the plain list of the public
     * grade scales. [onImported] says that a copy was just stored, [onOpenCopy] that the teacher wants to see one they
     * have; [itemId] is the id of the grade scale or rubric of that [part].
     */
    @Composable
    operator fun invoke(
        modifier: Modifier,
        place: ImportPlace,
        onPlaceChange: (ImportPlace) -> Unit,
        onImported: (part: ImportPart, itemId: String) -> Unit,
        onOpenCopy: (part: ImportPart, itemId: String) -> Unit,
    )
}
