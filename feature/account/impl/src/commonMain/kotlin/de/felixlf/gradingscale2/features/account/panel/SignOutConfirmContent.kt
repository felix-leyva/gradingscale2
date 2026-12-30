package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_stays
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_stay_signed_in
import de.felixlf.gradingscale2.core.ui.resources.account_sign_out
import de.felixlf.gradingscale2.core.ui.resources.first_sync_sign_out_failed
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.entities.features.account.panel.PanelSignOut
import de.felixlf.gradingscale2.entities.features.account.panel.SignOutStep
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The question before signing out (v1 10). There is a choice only where the data can go. */
@Composable
internal fun SignOutConfirmContent(
    signOut: PanelSignOut,
    choice: SignOutStep.Choice,
    waitingChanges: Int,
    onCommand: (AccountPanelCommand) -> Unit = {},
) {
    StepColumn(title = stringResource(Res.string.account_panel_sign_out_title)) {
        if (waitingChanges > 0) SignOutWaitingNotice(waitingChanges, removes = choice.removes)
        if (choice.canRemove) {
            SignOutDataChoice(
                removes = choice.removes,
                enabled = !signOut.isRunning,
                onChoose = { onCommand(AccountPanelCommand.ChooseLocalData(it)) },
            )
        } else {
            Text(stringResource(Res.string.account_panel_sign_out_stays), style = MaterialTheme.typography.bodyMedium)
        }
        if (signOut.hasFailed) FormMessage(stringResource(Res.string.first_sync_sign_out_failed), isError = true)
        PrimaryButton(
            text = stringResource(Res.string.account_panel_stay_signed_in),
            isBusy = false,
            onClick = { onCommand(AccountPanelCommand.StaySignedIn) },
        )
        SecondaryButton(
            text = stringResource(Res.string.account_sign_out),
            enabled = true,
            isBusy = signOut.isRunning,
            onClick = { onCommand(AccountPanelCommand.SignOut) },
            contentColor = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun SignOutConfirmPreview(darkTheme: Boolean, signOut: PanelSignOut, choice: SignOutStep.Choice, waiting: Int = 0) =
    AppTheme(darkTheme = darkTheme) {
        Surface { SignOutConfirmContent(signOut, choice, waiting) }
    }

@Preview(widthDp = 390)
@Composable
private fun SignOutConfirmLightPreview() =
    SignOutConfirmPreview(darkTheme = false, PanelSignOut(), SignOutStep.Choice(canRemove = true), waiting = 5)

@Preview(widthDp = 390)
@Composable
private fun SignOutConfirmRemoveDarkPreview() =
    SignOutConfirmPreview(darkTheme = true, PanelSignOut(), SignOutStep.Choice(canRemove = true, removes = true), waiting = 1)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SignOutConfirmFailedDarkPreview() =
    SignOutConfirmPreview(darkTheme = true, PanelSignOut(hasFailed = true), SignOutStep.Choice(canRemove = false))
