package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_confirm_email_description
import de.felixlf.gradingscale2.core.ui.resources.account_confirm_email_state
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_description
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_state
import de.felixlf.gradingscale2.core.ui.resources.account_expired_description
import de.felixlf.gradingscale2.core.ui.resources.account_expired_state
import de.felixlf.gradingscale2.core.ui.resources.account_offline_label
import de.felixlf.gradingscale2.core.ui.resources.account_paused_label
import de.felixlf.gradingscale2.core.ui.resources.account_signed_out_state
import de.felixlf.gradingscale2.core.ui.resources.account_synced_label
import de.felixlf.gradingscale2.core.ui.resources.account_syncing_label
import de.felixlf.gradingscale2.core.ui.resources.account_to_check_description
import de.felixlf.gradingscale2.core.ui.resources.account_to_check_label
import de.felixlf.gradingscale2.core.ui.resources.account_update_description
import de.felixlf.gradingscale2.core.ui.resources.account_update_state
import org.jetbrains.compose.resources.stringResource

/** Says in words what the mark on the gear warns of. Null where there is no warning. */
@Composable
internal fun accountWarningState(indicator: AccountIndicator): String? = when (indicator) {
    AccountIndicator.Unknown,
    AccountIndicator.SignedOut,
    AccountIndicator.SignedIn,
    AccountIndicator.Synced,
    AccountIndicator.Syncing,
    AccountIndicator.Offline,
    AccountIndicator.Paused,
    -> null
    AccountIndicator.ToLookAt -> stringResource(Res.string.account_to_check_description)
    AccountIndicator.UpdateNeeded -> stringResource(Res.string.account_update_description)
    AccountIndicator.EmailNotConfirmed -> stringResource(Res.string.account_confirm_email_description)
    AccountIndicator.Expired -> stringResource(Res.string.account_expired_description)
    AccountIndicator.DeletionOpen -> stringResource(Res.string.account_deletion_description)
}

/** The value beside "Account and sync" in the settings. Null where nothing is known, or where only "signed in" could be said. */
@Composable
fun accountRowState(indicator: AccountIndicator): String? = when (indicator) {
    AccountIndicator.Unknown, AccountIndicator.SignedIn -> null
    AccountIndicator.SignedOut -> stringResource(Res.string.account_signed_out_state)
    AccountIndicator.Synced -> stringResource(Res.string.account_synced_label)
    AccountIndicator.Syncing -> stringResource(Res.string.account_syncing_label)
    AccountIndicator.Offline -> stringResource(Res.string.account_offline_label)
    AccountIndicator.Paused -> stringResource(Res.string.account_paused_label)
    AccountIndicator.ToLookAt -> stringResource(Res.string.account_to_check_label)
    AccountIndicator.UpdateNeeded -> stringResource(Res.string.account_update_state)
    AccountIndicator.EmailNotConfirmed -> stringResource(Res.string.account_confirm_email_state)
    AccountIndicator.Expired -> stringResource(Res.string.account_expired_state)
    AccountIndicator.DeletionOpen -> stringResource(Res.string.account_deletion_state)
}
