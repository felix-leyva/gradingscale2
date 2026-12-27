package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_other_ways
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The way back for a teacher whose account is a Google one, and whom the window has led to an email form. */
@Composable
internal fun OtherWaysLink(uiState: SignInUIState, onCommand: (SignInCommand) -> Unit = {}) {
    if (!uiState.canUseGoogle) return
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LinkButton(
            text = stringResource(Res.string.account_other_ways),
            enabled = !uiState.isBusy,
            onClick = { onCommand(SignInCommand.ShowProviders) },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun OtherWaysLinkPreview() = AppTheme(darkTheme = false) {
    Surface { OtherWaysLink(SignInUIState(canUseGoogle = true)) }
}
