package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_data_stays
import de.felixlf.gradingscale2.core.ui.resources.account_label
import de.felixlf.gradingscale2.core.ui.resources.account_methods_title
import de.felixlf.gradingscale2.core.ui.resources.account_sign_out
import de.felixlf.gradingscale2.core.ui.resources.account_signed_in_as
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInError
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The way out for who is signed in. It asks nothing before signing out, because nothing is lost. */
@Composable
internal fun SignedInStep(uiState: SignInUIState, onCommand: (SignInCommand) -> Unit = {}) {
    StepColumn(title = stringResource(Res.string.account_label)) {
        // Not every provider tells the address.
        if (uiState.email.isNotEmpty()) {
            TextWithAddress(sentence = stringResource(Res.string.account_signed_in_as, uiState.email), address = uiState.email)
        }
        Text(text = stringResource(Res.string.account_data_stays), color = MaterialTheme.colorScheme.onSurfaceVariant)
        uiState.notice?.let { FormMessage(it.text(), isError = false) }
        uiState.error.formText()?.let { FormMessage(it, isError = true) }
        if (uiState.hasSyncChanges) {
            SyncChangesRow(enabled = !uiState.isBusy, onClick = { onCommand(SignInCommand.ShowSyncChanges) })
        }
        SecondaryButton(
            text = stringResource(Res.string.account_methods_title),
            enabled = !uiState.isBusy,
            onClick = { onCommand(SignInCommand.ShowSignInMethods) },
        )
        SecondaryButton(
            text = stringResource(Res.string.account_sign_out),
            enabled = true,
            isBusy = uiState.isBusy,
            onClick = { onCommand(SignInCommand.SignOut) },
        )
        DeleteAccountLink(uiState, onCommand)
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignedInStepPreview() = AppTheme(darkTheme = false) {
    Surface { SignedInStep(SignInUIState(step = SignInStep.SignedIn, email = "felix@example.com")) }
}

@Preview(widthDp = 390)
@Composable
private fun SignedInStepErrorDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        SignedInStep(
            SignInUIState(
                step = SignInStep.SignedIn,
                email = "felix@example.com",
                hasSyncChanges = true,
                error = SignInError.Account(AccountError.Unexpected("sign_out")),
            ),
        )
    }
}
