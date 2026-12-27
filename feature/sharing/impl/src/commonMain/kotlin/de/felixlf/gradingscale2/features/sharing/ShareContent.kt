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
    countryName: String,
    countryField: @Composable (Modifier) -> Unit,
    onCommand: (ShareCommand) -> Unit = {},
    onSignIn: (() -> Unit)? = null,
    onClose: () -> Unit = {},
) {
    when (uiState) {
        ShareUIState.Loading -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is ShareUIState.Blocked -> ShareBlockedContent(blocker = uiState.blocker, onClose = onClose)
        is ShareUIState.Form -> ShareFormContent(
            form = uiState,
            layout = layout,
            countryField = countryField,
            onCommand = onCommand,
            onSignIn = onSignIn,
            onCancel = onClose,
        )
        is ShareUIState.Done -> ShareDoneContent(done = uiState, countryName = countryName, onDone = onClose)
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareContentLoadingPreview() = AppTheme(darkTheme = false) {
    Surface { ShareContent(uiState = ShareUIState.Loading, layout = AdaptiveLayout.Phone, countryName = "", countryField = {}) }
}
