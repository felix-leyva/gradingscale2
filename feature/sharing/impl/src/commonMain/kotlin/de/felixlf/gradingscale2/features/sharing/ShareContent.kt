package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.sharing.ShareCommand
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout

/** The body of the share window in each of its states. */
@Composable
internal fun ShareContent(
    uiState: ShareUIState,
    layout: AdaptiveLayout,
    onCommand: (ShareCommand) -> Unit = {},
    onSignIn: (() -> Unit)? = null,
    onClose: () -> Unit = {},
    onMySharedItems: () -> Unit = {},
    onReadRules: () -> Unit = {},
) {
    when (uiState) {
        ShareUIState.Loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is ShareUIState.Blocked -> ShareBlockedContent(
            blocker = uiState.blocker,
            onClose = onClose,
            onMySharedItems = onMySharedItems,
        )
        is ShareUIState.Rules -> SharingRulesContent(
            layout = layout,
            onDismiss = onClose,
            onAccept = { onCommand(ShareCommand.AcceptRules) },
            hasChanged = uiState.hasChanged,
            isAccepting = uiState.isAccepting,
            hasFailed = uiState.hasFailed,
        )
        is ShareUIState.Form -> ShareFormContent(
            form = uiState,
            layout = layout,
            onCommand = onCommand,
            onSignIn = onSignIn,
            onCancel = onClose,
            onMySharedItems = onMySharedItems,
            onReadRules = onReadRules,
        )
        is ShareUIState.Done -> ShareDoneContent(done = uiState, onDone = onClose, onMySharedItems = onMySharedItems)
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareContentLoadingPreview() = AppTheme(darkTheme = false) {
    Surface { ShareContent(uiState = ShareUIState.Loading, layout = AdaptiveLayout.Phone) }
}
