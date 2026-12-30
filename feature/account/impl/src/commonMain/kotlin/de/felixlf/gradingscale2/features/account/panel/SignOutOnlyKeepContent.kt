package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_only_keep_deleted
import de.felixlf.gradingscale2.core.ui.resources.account_panel_only_keep_not_on_server
import de.felixlf.gradingscale2.core.ui.resources.account_panel_only_keep_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_and_keep
import de.felixlf.gradingscale2.core.ui.resources.account_panel_stay_signed_in
import de.felixlf.gradingscale2.core.ui.resources.first_sync_sign_out_failed
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.entities.features.account.panel.OnlyKeepReason
import de.felixlf.gradingscale2.entities.features.account.panel.PanelSignOut
import de.felixlf.gradingscale2.entities.features.account.panel.SignOutStep
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Still signed in: why the data can only be kept. */
@Composable
internal fun SignOutOnlyKeepContent(
    signOut: PanelSignOut,
    reason: OnlyKeepReason,
    onCommand: (AccountPanelCommand) -> Unit = {},
) {
    val why = when (reason) {
        OnlyKeepReason.NotOnServer -> Res.string.account_panel_only_keep_not_on_server
        OnlyKeepReason.AccountBeingDeleted -> Res.string.account_panel_only_keep_deleted
    }
    StepColumn(title = stringResource(Res.string.account_panel_only_keep_title)) {
        Text(stringResource(why), style = MaterialTheme.typography.bodyMedium)
        if (signOut.hasFailed) FormMessage(stringResource(Res.string.first_sync_sign_out_failed), isError = true)
        PrimaryButton(
            text = stringResource(Res.string.account_panel_stay_signed_in),
            isBusy = false,
            onClick = { onCommand(AccountPanelCommand.StaySignedIn) },
        )
        SecondaryButton(
            text = stringResource(Res.string.account_panel_sign_out_and_keep),
            enabled = true,
            isBusy = signOut.isRunning,
            onClick = { onCommand(AccountPanelCommand.SignOutAndKeep) },
        )
    }
}

@Composable
private fun SignOutOnlyKeepPreview(darkTheme: Boolean, reason: OnlyKeepReason) = AppTheme(darkTheme = darkTheme) {
    Surface { SignOutOnlyKeepContent(PanelSignOut(SignOutStep.OnlyKeep(reason)), reason) }
}

@Preview(widthDp = 390)
@Composable
private fun SignOutOnlyKeepLightPreview() = SignOutOnlyKeepPreview(darkTheme = false, OnlyKeepReason.NotOnServer)

@Preview(widthDp = 390)
@Composable
private fun SignOutOnlyKeepDarkPreview() = SignOutOnlyKeepPreview(darkTheme = true, OnlyKeepReason.AccountBeingDeleted)
