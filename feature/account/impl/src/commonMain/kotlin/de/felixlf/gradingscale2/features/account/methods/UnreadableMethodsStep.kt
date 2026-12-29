package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_done
import de.felixlf.gradingscale2.core.ui.resources.account_methods_retry
import de.felixlf.gradingscale2.core.ui.resources.account_methods_title
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsError
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsStep
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIState
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UnreadableMethodsStep(
    uiState: SignInMethodsUIState,
    onCommand: (SignInMethodsCommand) -> Unit = {},
    onDone: () -> Unit = {},
) {
    StepColumn(title = stringResource(Res.string.account_methods_title)) {
        uiState.error?.let { FormMessage(it.text(), isError = true) }
        PrimaryButton(
            text = stringResource(Res.string.account_methods_retry),
            isBusy = uiState.isBusy,
            onClick = { onCommand(SignInMethodsCommand.Retry) },
        )
        SecondaryButton(text = stringResource(Res.string.account_methods_done), enabled = true, onClick = onDone)
    }
}

@Preview(widthDp = 390)
@Composable
private fun UnreadableMethodsStepPreview() = AppTheme(darkTheme = false) {
    val offline = SignInMethodsError.Change(ChangeSignInError.Failed(AccountError.Offline))
    Surface { UnreadableMethodsStep(previewMethods.copy(step = SignInMethodsStep.Unreadable, error = offline)) }
}
