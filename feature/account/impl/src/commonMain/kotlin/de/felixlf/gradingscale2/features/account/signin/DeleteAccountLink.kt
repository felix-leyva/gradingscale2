package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_entry
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Shown only where an account can be deleted completely (v2 06). */
@Composable
internal fun DeleteAccountLink(uiState: SignInUIState, onCommand: (SignInCommand) -> Unit = {}) {
    if (!uiState.canDeleteAccount) return
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        LinkButton(
            text = stringResource(Res.string.account_delete_entry),
            enabled = !uiState.isBusy,
            onClick = { onCommand(SignInCommand.DeleteAccount) },
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun DeleteAccountLinkPreview() = AppTheme(darkTheme = false) {
    Surface { DeleteAccountLink(SignInUIState(canDeleteAccount = true)) }
}
