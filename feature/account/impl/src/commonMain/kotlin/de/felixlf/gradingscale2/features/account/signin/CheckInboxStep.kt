package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_earlier
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_local
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_local_not_sent
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_not_sent
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_opened
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_sent
import de.felixlf.gradingscale2.core.ui.resources.account_inbox_title
import de.felixlf.gradingscale2.core.ui.resources.account_other_address
import de.felixlf.gradingscale2.core.ui.resources.account_send_again
import de.felixlf.gradingscale2.core.ui.resources.settings_title
import de.felixlf.gradingscale2.entities.features.account.signin.ConfirmationMail
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInError
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.WindowLinkRow
import org.jetbrains.compose.resources.stringResource

/**
 * Waits for the address to be confirmed. It claims a mail was sent only if one was. Until then the account button always
 * leads here, so the settings need a way from here too.
 */
@Composable
internal fun CheckInboxStep(
    uiState: SignInUIState,
    mail: ConfirmationMail,
    onCommand: (SignInCommand) -> Unit = {},
    onSettings: () -> Unit = {},
) {
    StepColumn(title = stringResource(Res.string.account_inbox_title), icon = Icons.Outlined.Email) {
        TextWithAddress(sentence = stringResource(mail.sentence(), uiState.email), address = uiState.email)
        Text(
            text = stringResource(mail.whatStaysLocal()),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        uiState.error.formText()?.let { FormMessage(it, isError = true) }
        uiState.notice?.let { FormMessage(it.text(), isError = false) }
        PrimaryButton(
            text = stringResource(Res.string.account_inbox_opened),
            isBusy = uiState.isBusy,
            onClick = { onCommand(SignInCommand.ConfirmLinkOpened) },
        )
        SecondaryButton(
            text = stringResource(Res.string.account_send_again),
            enabled = !uiState.isBusy,
            onClick = { onCommand(SignInCommand.ResendConfirmation) },
        )
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinkButton(
                text = stringResource(Res.string.account_other_address),
                enabled = !uiState.isBusy,
                onClick = { onCommand(SignInCommand.UseAnotherAddress) },
            )
        }
        WindowLinkRow(Icons.Filled.Settings, stringResource(Res.string.settings_title), enabled = !uiState.isBusy, onClick = onSettings)
        DeleteAccountLink(uiState, onCommand)
    }
}

private fun ConfirmationMail.sentence() = when (this) {
    ConfirmationMail.Sent -> Res.string.account_inbox_sent
    ConfirmationMail.NotSent -> Res.string.account_inbox_not_sent
    ConfirmationMail.Earlier -> Res.string.account_inbox_earlier
}

/** "Until then" needs a sentence before it which says until when; after a failed send there is none. */
private fun ConfirmationMail.whatStaysLocal() = when (this) {
    ConfirmationMail.NotSent -> Res.string.account_inbox_local_not_sent
    ConfirmationMail.Sent, ConfirmationMail.Earlier -> Res.string.account_inbox_local
}

@Preview(widthDp = 390)
@Composable
private fun CheckInboxStepSentPreview() = AppTheme(darkTheme = false) {
    Surface {
        CheckInboxStep(
            uiState = SignInUIState(step = SignInStep.CheckInbox(ConfirmationMail.Sent), email = "felix@example.com"),
            mail = ConfirmationMail.Sent,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun CheckInboxStepNotSentDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        CheckInboxStep(
            uiState = SignInUIState(
                step = SignInStep.CheckInbox(ConfirmationMail.NotSent),
                email = "felix@example.com",
                error = SignInError.Account(AccountError.TooManyAttempts),
            ),
            mail = ConfirmationMail.NotSent,
        )
    }
}
