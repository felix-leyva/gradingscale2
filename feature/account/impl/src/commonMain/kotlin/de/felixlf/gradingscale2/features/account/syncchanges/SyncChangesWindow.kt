package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import arrow.core.Either
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_title
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesCommand
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncReportMail
import de.felixlf.gradingscale2.uicomponents.AppContact
import de.felixlf.gradingscale2.uicomponents.adaptive.AppModalBottomSheet
import de.felixlf.gradingscale2.uicomponents.adaptive.SidePanel
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import org.jetbrains.compose.resources.stringResource

/** A sheet, or beside the navigation rail of [railWidth] a panel. */
@Composable
internal fun SyncChangesWindow(
    railWidth: Dp?,
    onDismiss: () -> Unit,
    onOpenClass: (classId: String) -> Unit,
    viewModel: SyncChangesViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val content = @Composable { contentPadding: PaddingValues ->
        SyncChangesContent(
            uiState = uiState,
            contentPadding = contentPadding,
            onCommand = viewModel::sendCommand,
            onOpenClass = onOpenClass,
            onSendReport = { notice ->
                val mail = SyncReportMail.uri(AppContact.EMAIL, notice.subject.collection, notice.code, BuildConfigs.VERSION_CODE)
                if (Either.catch { uriHandler.openUri(mail) }.isLeft()) {
                    viewModel.sendCommand(SyncChangesCommand.ReportNotOpened(notice.subject))
                }
            },
        )
    }
    if (railWidth == null) {
        AppModalBottomSheet(onDismissRequest = onDismiss) { content(PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp)) }
    } else {
        SidePanel(onDismissRequest = onDismiss, railWidth = railWidth, title = stringResource(Res.string.sync_changes_title)) {
            content(PaddingValues(20.dp))
        }
    }
}
