package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_remove_body
import de.felixlf.gradingscale2.core.ui.resources.account_methods_remove_button
import de.felixlf.gradingscale2.core.ui.resources.account_methods_remove_title
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsStep
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIState
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** One more tap, so a slip does not take a way to sign in. */
@Composable
internal fun ConfirmRemovalStep(
    uiState: SignInMethodsUIState,
    provider: AccountProvider,
    onCommand: (SignInMethodsCommand) -> Unit = {},
) {
    StepColumn(title = stringResource(Res.string.account_methods_remove_title, provider.label())) {
        Text(text = stringResource(Res.string.account_methods_remove_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        uiState.error?.let { FormMessage(it.text(), isError = true) }
        SecondaryButton(
            text = stringResource(Res.string.account_methods_remove_button),
            enabled = true,
            isBusy = uiState.isBusy,
            onClick = { onCommand(SignInMethodsCommand.Remove) },
            contentColor = MaterialTheme.colorScheme.error,
        )
        BackLink(uiState.isBusy, onCommand)
    }
}

@Preview(widthDp = 390)
@Composable
private fun ConfirmRemovalStepPreview() = AppTheme(darkTheme = false) {
    val state = previewBothMethods.copy(step = SignInMethodsStep.ConfirmRemoval(AccountProvider.Password))
    Surface { ConfirmRemovalStep(state, AccountProvider.Password) }
}
