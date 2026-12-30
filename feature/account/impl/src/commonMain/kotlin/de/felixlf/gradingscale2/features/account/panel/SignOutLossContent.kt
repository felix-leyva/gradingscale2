package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_changes
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_old_app
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_loss_unchecked
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_and_keep
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_and_remove
import de.felixlf.gradingscale2.core.ui.resources.account_panel_stay_signed_in
import de.felixlf.gradingscale2.core.ui.resources.first_sync_sign_out_failed
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.entities.features.account.panel.PanelSignOut
import de.felixlf.gradingscale2.entities.features.account.panel.SignOutStep
import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Names every part of the [loss] before a removal which cannot be undone. The last button agrees to exactly that. */
@Composable
internal fun SignOutLossContent(
    signOut: PanelSignOut,
    loss: SignOutLoss,
    isRemoveArmed: Boolean = true,
    onCommand: (AccountPanelCommand) -> Unit = {},
) {
    StepColumn(title = stringResource(Res.string.account_panel_loss_title)) {
        Text(stringResource(Res.string.account_panel_loss_body), style = MaterialTheme.typography.bodyMedium)
        lossSentences(loss).forEach { sentence -> Text("\u2022 $sentence", style = MaterialTheme.typography.bodyLarge) }
        if (signOut.hasFailed) FormMessage(stringResource(Res.string.first_sync_sign_out_failed), isError = true)
        PrimaryButton(
            text = stringResource(Res.string.account_panel_stay_signed_in),
            isBusy = signOut.isRunning,
            onClick = { onCommand(AccountPanelCommand.StaySignedIn) },
        )
        SecondaryButton(
            text = stringResource(Res.string.account_panel_sign_out_and_keep),
            enabled = !signOut.isRunning,
            onClick = { onCommand(AccountPanelCommand.SignOutAndKeep) },
        )
        SecondaryButton(
            text = stringResource(Res.string.account_panel_sign_out_and_remove),
            enabled = isRemoveArmed && !signOut.isRunning,
            onClick = { onCommand(AccountPanelCommand.SignOutAndLose(loss)) },
            contentColor = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun lossSentences(loss: SignOutLoss): List<String> = listOfNotNull(
    loss.unsentChanges.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.account_panel_loss_changes, it, it) },
    if (loss.isServerUnchecked) stringResource(Res.string.account_panel_loss_unchecked) else null,
    if (loss.hasOldAppData) stringResource(Res.string.account_panel_loss_old_app) else null,
)

@Composable
private fun SignOutLossPreview(darkTheme: Boolean, loss: SignOutLoss) = AppTheme(darkTheme = darkTheme) {
    Surface { SignOutLossContent(PanelSignOut(SignOutStep.MayLose(loss)), loss) }
}

@Preview(widthDp = 390)
@Composable
private fun SignOutLossLightPreview() =
    SignOutLossPreview(darkTheme = false, SignOutLoss(unsentChanges = 5, isServerUnchecked = true, hasOldAppData = true))

@Preview(widthDp = 390)
@Composable
private fun SignOutLossDarkPreview() = SignOutLossPreview(darkTheme = true, SignOutLoss(unsentChanges = 1))
