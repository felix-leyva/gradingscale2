package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_button
import de.felixlf.gradingscale2.core.ui.resources.account_delete_google
import de.felixlf.gradingscale2.core.ui.resources.account_delete_password_hint
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.entities.features.account.delete.SignInProofKind
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.PasswordField
import org.jetbrains.compose.resources.stringResource

/** Signing in once more is what deletes: not everybody who holds the device may do that. */
@Composable
internal fun DeletionProof(uiState: DeleteAccountUIState, password: TextFieldState, onCommand: (DeleteAccountCommand) -> Unit = {}) =
    when (uiState.proof) {
        SignInProofKind.Google -> SecondaryButton(
            text = stringResource(Res.string.account_delete_google),
            enabled = true,
            isBusy = uiState.isBusy,
            onClick = { onCommand(DeleteAccountCommand.DeleteWithGoogle) },
            contentColor = MaterialTheme.colorScheme.error,
        )
        SignInProofKind.Password -> PasswordProof(uiState, password, onCommand)
    }

@Composable
private fun PasswordProof(uiState: DeleteAccountUIState, password: TextFieldState, onCommand: (DeleteAccountCommand) -> Unit) {
    val submit = { onCommand(DeleteAccountCommand.DeleteWithPassword(password.text.toString())) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = stringResource(Res.string.account_delete_password_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        PasswordField(
            state = password,
            isNewPassword = false,
            enabled = !uiState.isBusy,
            errorText = uiState.message?.takeIf { it.isAboutPassword }?.text(),
            onDone = submit,
        )
        SecondaryButton(
            text = stringResource(Res.string.account_delete_button),
            enabled = true,
            isBusy = uiState.isBusy,
            onClick = submit,
            contentColor = MaterialTheme.colorScheme.error,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun DeletionProofPasswordPreview() = AppTheme(darkTheme = false) {
    Surface { DeletionProof(previewDeletion, password = remember { TextFieldState() }) }
}

@Preview(widthDp = 390)
@Composable
private fun DeletionProofGoogleDarkPreview() = AppTheme(darkTheme = true) {
    Surface { DeletionProof(previewDeletion.copy(proof = SignInProofKind.Google), password = remember { TextFieldState() }) }
}
