package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_continue_google
import de.felixlf.gradingscale2.core.ui.resources.account_exists_cancel
import de.felixlf.gradingscale2.core.ui.resources.account_exists_either
import de.felixlf.gradingscale2.core.ui.resources.account_exists_note
import de.felixlf.gradingscale2.core.ui.resources.account_exists_password
import de.felixlf.gradingscale2.core.ui.resources.account_exists_password_only
import de.felixlf.gradingscale2.core.ui.resources.account_exists_title
import de.felixlf.gradingscale2.core.ui.resources.account_exists_use_password
import de.felixlf.gradingscale2.core.ui.resources.account_forgot_password
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in
import de.felixlf.gradingscale2.core.ui.resources.google_g
import de.felixlf.gradingscale2.entities.features.account.signin.ExistingWay
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.EmailField
import de.felixlf.gradingscale2.uicomponents.account.PasswordField
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Signing in the way the account has leads to adding the other one, so there is no second account (v2 05). */
@Composable
internal fun AlreadyHasAccountStep(
    uiState: SignInUIState,
    step: SignInStep.AlreadyHasAccount,
    password: TextFieldState,
    onCommand: (SignInCommand) -> Unit = {},
) {
    StepColumn(title = stringResource(Res.string.account_exists_title)) {
        // Not every refusal tells the address.
        if (step.address.isNotEmpty()) {
            TextWithAddress(sentence = stringResource(uiState.sentence(step.way), step.address), address = step.address)
        }
        when (step.way) {
            ExistingWay.GoogleOrPassword -> GoogleOrPasswordButtons(uiState, onCommand)
            ExistingWay.Password -> PasswordForm(uiState, needsAddress = step.address.isEmpty(), password, onCommand)
        }
        NoteCard(icon = Icons.Outlined.Person, text = stringResource(Res.string.account_exists_note))
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinkButton(
                text = stringResource(Res.string.account_exists_cancel),
                enabled = !uiState.isBusy,
                onClick = { onCommand(SignInCommand.ShowProviders) },
            )
        }
    }
}

private fun SignInUIState.sentence(way: ExistingWay) = when (way) {
    ExistingWay.GoogleOrPassword -> Res.string.account_exists_either
    ExistingWay.Password -> if (canAddGoogle) Res.string.account_exists_password else Res.string.account_exists_password_only
}

@Composable
private fun ColumnScope.GoogleOrPasswordButtons(uiState: SignInUIState, onCommand: (SignInCommand) -> Unit) {
    SecondaryButton(
        text = stringResource(Res.string.account_continue_google),
        enabled = true,
        isBusy = uiState.isBusy,
        onClick = { onCommand(SignInCommand.ContinueWithGoogle) },
        contentColor = MaterialTheme.colorScheme.onSurface,
        icon = painterResource(Res.drawable.google_g),
        iconTint = Color.Unspecified,
    )
    uiState.error.formText()?.let { FormMessage(it, isError = true) }
    SecondaryButton(
        text = stringResource(Res.string.account_exists_use_password),
        enabled = !uiState.isBusy,
        onClick = { onCommand(SignInCommand.ShowSignIn) },
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun ColumnScope.PasswordForm(
    uiState: SignInUIState,
    needsAddress: Boolean,
    password: TextFieldState,
    onCommand: (SignInCommand) -> Unit,
) {
    val submit = { onCommand(SignInCommand.SubmitSignIn(password.text.toString())) }
    if (needsAddress) {
        EmailField(
            value = uiState.email,
            onValueChange = { onCommand(SignInCommand.SetEmail(it)) },
            enabled = !uiState.isBusy,
            errorText = uiState.error.textAt(SignInErrorPlace.Email),
        )
    }
    PasswordField(
        state = password,
        isNewPassword = false,
        enabled = !uiState.isBusy,
        errorText = uiState.error.textAt(SignInErrorPlace.Password),
        onDone = submit,
    )
    LinkButton(
        text = stringResource(Res.string.account_forgot_password),
        enabled = !uiState.isBusy,
        onClick = { onCommand(SignInCommand.ShowForgotPassword) },
    )
    // Without an email field, an error about the address has nowhere else to be said.
    val fields = listOfNotNull(SignInErrorPlace.Email.takeIf { needsAddress }, SignInErrorPlace.Password)
    uiState.error.formText(*fields.toTypedArray())?.let { FormMessage(it, isError = true) }
    PrimaryButton(text = stringResource(Res.string.account_sign_in), isBusy = uiState.isBusy, onClick = submit)
}

@Preview(widthDp = 390)
@Composable
private fun AlreadyHasAccountStepEitherPreview() = AlreadyHasAccountPreview(ExistingWay.GoogleOrPassword, darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun AlreadyHasAccountStepPasswordDarkPreview() = AlreadyHasAccountPreview(ExistingWay.Password, darkTheme = true)

@Composable
private fun AlreadyHasAccountPreview(way: ExistingWay, darkTheme: Boolean) = AppTheme(darkTheme) {
    Surface {
        val step = SignInStep.AlreadyHasAccount(way, "felix@example.com")
        AlreadyHasAccountStep(
            uiState = SignInUIState(step = step, email = step.address, canUseGoogle = true, canAddGoogle = true),
            step = step,
            password = remember { TextFieldState() },
        )
    }
}
