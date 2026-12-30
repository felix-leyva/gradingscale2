package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.entities.features.account.panel.PanelSignOut
import de.felixlf.gradingscale2.entities.features.account.panel.SignOutStep
import de.felixlf.gradingscale2.features.account.syncchanges.rememberIsConfirmArmed

/** What stands in the panel's place while signing out. */
@Composable
internal fun PanelSignOutContent(signOut: PanelSignOut, waitingChanges: Int, onCommand: (AccountPanelCommand) -> Unit) {
    when (val step = signOut.step) {
        is SignOutStep.Choice -> SignOutConfirmContent(signOut, step, waitingChanges, onCommand)
        // A larger loss is a new question, which must not take a tap meant for the one before.
        is SignOutStep.MayLose -> key(step.loss) {
            SignOutLossContent(signOut, step.loss, isRemoveArmed = rememberIsConfirmArmed(), onCommand)
        }
        is SignOutStep.OnlyKeep -> SignOutOnlyKeepContent(signOut, step.reason, onCommand)
        SignOutStep.DataKept -> SignOutDataKeptContent(onCommand)
    }
}
