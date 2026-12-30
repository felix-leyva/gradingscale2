package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_attention_label
import de.felixlf.gradingscale2.core.ui.resources.account_confirm_email_description
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_description
import de.felixlf.gradingscale2.core.ui.resources.account_expired_description
import de.felixlf.gradingscale2.core.ui.resources.account_label
import de.felixlf.gradingscale2.core.ui.resources.account_offline_description
import de.felixlf.gradingscale2.core.ui.resources.account_offline_label
import de.felixlf.gradingscale2.core.ui.resources.account_paused_description
import de.felixlf.gradingscale2.core.ui.resources.account_paused_label
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in
import de.felixlf.gradingscale2.core.ui.resources.account_synced_description
import de.felixlf.gradingscale2.core.ui.resources.account_synced_label
import de.felixlf.gradingscale2.core.ui.resources.account_syncing_description
import de.felixlf.gradingscale2.core.ui.resources.account_syncing_label
import de.felixlf.gradingscale2.core.ui.resources.account_to_check_description
import de.felixlf.gradingscale2.core.ui.resources.account_to_check_label
import de.felixlf.gradingscale2.core.ui.resources.account_update_description
import org.jetbrains.compose.resources.stringResource

/** The word under the button of a label rail: the mark is never told by its colour alone. */
@Composable
internal fun accountLabel(indicator: AccountIndicator): String = stringResource(
    when (indicator) {
        AccountIndicator.SignedOut -> Res.string.account_sign_in
        AccountIndicator.Unknown, AccountIndicator.SignedIn -> Res.string.account_label
        AccountIndicator.Synced -> Res.string.account_synced_label
        AccountIndicator.Syncing -> Res.string.account_syncing_label
        AccountIndicator.Offline -> Res.string.account_offline_label
        AccountIndicator.Paused -> Res.string.account_paused_label
        AccountIndicator.ToLookAt -> Res.string.account_to_check_label
        AccountIndicator.UpdateNeeded,
        AccountIndicator.EmailNotConfirmed,
        AccountIndicator.Expired,
        AccountIndicator.DeletionOpen,
        -> Res.string.account_attention_label
    },
)

/** Says in words what the mark shows. */
@Composable
internal fun accountDescription(indicator: AccountIndicator): String = stringResource(
    when (indicator) {
        AccountIndicator.SignedOut -> Res.string.account_sign_in
        AccountIndicator.Unknown, AccountIndicator.SignedIn -> Res.string.account_label
        AccountIndicator.Synced -> Res.string.account_synced_description
        AccountIndicator.Syncing -> Res.string.account_syncing_description
        AccountIndicator.Offline -> Res.string.account_offline_description
        AccountIndicator.Paused -> Res.string.account_paused_description
        AccountIndicator.ToLookAt -> Res.string.account_to_check_description
        AccountIndicator.UpdateNeeded -> Res.string.account_update_description
        AccountIndicator.EmailNotConfirmed -> Res.string.account_confirm_email_description
        AccountIndicator.Expired -> Res.string.account_expired_description
        AccountIndicator.DeletionOpen -> Res.string.account_deletion_description
    },
)
