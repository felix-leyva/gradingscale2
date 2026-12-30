package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_keep_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_keep_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_stay_signed_in
import de.felixlf.gradingscale2.core.ui.resources.account_sign_out
import de.felixlf.gradingscale2.core.ui.resources.first_sync_sign_out_failed
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.entities.features.account.panel.PanelSignOut
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.RadioCard
import org.jetbrains.compose.resources.stringResource

/**
 * The question before signing out (v1 10). Keeping the data is the one choice so far; removing it, with its warning about
 * changes which have not synced, comes with #121's third part.
 */
@Composable
internal fun SignOutConfirmContent(signOut: PanelSignOut, onCommand: (AccountPanelCommand) -> Unit = {}) {
    StepColumn(title = stringResource(Res.string.account_panel_sign_out_title)) {
        RadioCard(
            title = stringResource(Res.string.account_delete_keep_title),
            subtitle = stringResource(Res.string.account_panel_sign_out_keep_body),
            isSelected = true,
            onSelect = {},
        )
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
private fun SignOutConfirmPreview(darkTheme: Boolean, signOut: PanelSignOut) = AppTheme(darkTheme = darkTheme) {
    Surface { SignOutConfirmContent(signOut) }
}

@Preview(widthDp = 390)
@Composable
private fun SignOutConfirmLightPreview() = SignOutConfirmPreview(darkTheme = false, PanelSignOut())

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SignOutConfirmFailedDarkPreview() = SignOutConfirmPreview(darkTheme = true, PanelSignOut(hasFailed = true))
