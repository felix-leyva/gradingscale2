package de.felixlf.gradingscale2.feature.importer.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

fun interface ImporterScreenEntry {
    /**
     * Without sharing the screen shows the public grade scales and the example rubrics (#350), one part of [place] at a
     * time; its country, [onImported], [moderation] and [rulesWindow] are used only where sharing is available.
     * [onImported] says that a copy was just stored, [onOpenCopy] that the teacher wants to see one they
     * have; [itemId] is the id of the grade scale or rubric of that [part]. [moderation] draws what can be done about a
     * shared item and who shared it; null offers no "Report or block" and no "Hidden and blocked". [rulesWindow] shows
     * the sharing rules: before the first shared item opens, and with [isReading] from a link, to read them only. Null
     * offers no link and, where sharing is available, opens no shared item.
     */
    @Composable
    operator fun invoke(
        modifier: Modifier,
        place: ImportPlace,
        onPlaceChange: (ImportPlace) -> Unit,
        onImported: (part: ImportPart, itemId: String) -> Unit,
        onOpenCopy: (part: ImportPart, itemId: String) -> Unit,
        moderation: ModerationSlots?,
        rulesWindow: (@Composable (isReading: Boolean, onAccepted: () -> Unit, onDismiss: () -> Unit) -> Unit)?,
    )
}
