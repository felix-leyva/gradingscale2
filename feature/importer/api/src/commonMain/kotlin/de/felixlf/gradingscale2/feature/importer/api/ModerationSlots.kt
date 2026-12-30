package de.felixlf.gradingscale2.feature.importer.api

import androidx.compose.runtime.Composable

/**
 * What the app draws over the preview of a shared item (#298): the menu behind "Report or block", which only tells what was
 * chosen, and the windows. Hiding and blocking are done by the Import screen itself.
 */
class ModerationSlots(
    val reportWindow: @Composable (part: ImportPart, shareId: String, onDismiss: () -> Unit) -> Unit,
    val menu: @Composable (
        share: PreviewedShare,
        expanded: Boolean,
        onDismiss: () -> Unit,
        onReportItem: () -> Unit,
        onHide: () -> Unit,
        onReportPerson: () -> Unit,
        onBlock: () -> Unit,
    ) -> Unit,
    val personReportWindow: @Composable (share: PreviewedShare, onDismiss: () -> Unit) -> Unit,
    val blockQuestion: @Composable (share: PreviewedShare, onBlock: () -> Unit, onDismiss: () -> Unit) -> Unit,
)
