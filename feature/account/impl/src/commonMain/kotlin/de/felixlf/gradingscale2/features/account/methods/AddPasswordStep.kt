package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_add_password_body
import de.felixlf.gradingscale2.core.ui.resources.account_methods_add_password_button
import de.felixlf.gradingscale2.core.ui.resources.account_methods_add_password_title
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsError
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsStep
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIState
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.features.account.signin.TextWithAddress
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.PasswordField
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AddPasswordStep(
    uiState: SignInMethodsUIState,
    password: TextFieldState,
    onCommand: (SignInMethodsCommand) -> Unit = {},
) {
    val submit = { onCommand(SignInMethodsCommand.SubmitPassword(password.text.toString())) }
    StepColumn(title = stringResource(Res.string.account_methods_add_password_title)) {
        TextWithAddress(
            sentence = stringResource(Res.string.account_methods_add_password_body, uiState.address),
            address = uiState.address,
        )
        PasswordField(
            state = password,
            isNewPassword = true,
            enabled = !uiState.isBusy,
            errorText = uiState.error?.takeIf { it.isAboutPassword() }?.text(),
            onDone = submit,
        )
        uiState.error?.takeUnless { it.isAboutPassword() }?.let { FormMessage(it.text(), isError = true) }
        PrimaryButton(text = stringResource(Res.string.account_methods_add_password_button), isBusy = uiState.isBusy, onClick = submit)
        BackLink(uiState.isBusy, onCommand)
    }
}

@Preview(widthDp = 390)
@Composable
private fun AddPasswordStepPreview() = AppTheme(darkTheme = false) {
    Surface { AddPasswordStep(previewMethods.copy(step = SignInMethodsStep.AddPassword), remember { TextFieldState() }) }
}

@Preview(widthDp = 390)
@Composable
private fun AddPasswordStepShortDarkPreview() = AppTheme(darkTheme = true) {
    val state = previewMethods.copy(step = SignInMethodsStep.AddPassword, error = SignInMethodsError.ShortPassword)
    Surface { AddPasswordStep(state, remember { TextFieldState("abc") }) }
}
