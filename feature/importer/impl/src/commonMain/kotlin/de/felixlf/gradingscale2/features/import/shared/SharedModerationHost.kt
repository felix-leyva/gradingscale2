package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.feature.importer.api.ModerationSlots

/**
 * "Report or block" over the preview (#298): gives [content] the menu for its header, or null where the app offers none, and
 * shows the window which was chosen.
 */
@Composable
internal fun SharedModerationHost(
    slots: ModerationSlots?,
    preview: SharedPreviewState,
    onCommand: (SharedImportCommand) -> Unit,
    content: @Composable (menu: SharedModerationMenu?) -> Unit,
) {
    val previewed = (preview as? SharedPreviewState.Open)?.id?.value
    // Saved, so that the window outlives a recreated screen. The preview does not outlive the process: without the one
    // it belongs to, the window is dropped, as nothing would show what it is about.
    var window by rememberSaveable { mutableStateOf<ModerationWindow?>(null) }
    var windowShare by rememberSaveable { mutableStateOf<String?>(null) }
    val close = {
        window = null
        windowShare = null
    }
    LaunchedEffect(previewed) { if (windowShare != previewed) close() }
    content(
        slots?.let {
            SharedModerationMenu { shown, expanded, onDismiss ->
                val open = { chosen: ModerationWindow ->
                    window = chosen
                    windowShare = shown.id.value
                }
                it.menu(
                    shown.asPreviewedShare(),
                    expanded,
                    onDismiss,
                    { open(ModerationWindow.ReportItem) },
                    { onCommand(SharedImportCommand.Hide) },
                    { open(ModerationWindow.ReportPerson) },
                    { open(ModerationWindow.BlockQuestion) },
                )
            }
        },
    )
    val shown = preview as? SharedPreviewState.Shown
    if (slots == null || shown == null || windowShare != shown.id.value) return
    val share = shown.asPreviewedShare()
    when (window) {
        ModerationWindow.ReportItem -> slots.reportWindow(share.part, share.shareId, close)
        ModerationWindow.ReportPerson -> slots.personReportWindow(share, close)
        ModerationWindow.BlockQuestion -> slots.blockQuestion(
            share,
            {
                close()
                onCommand(SharedImportCommand.Block)
            },
            close,
        )
        null -> Unit
    }
}
