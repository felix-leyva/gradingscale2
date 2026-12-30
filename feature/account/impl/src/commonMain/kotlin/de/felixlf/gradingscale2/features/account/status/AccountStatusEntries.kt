package de.felixlf.gradingscale2.features.account.status

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIState
import de.felixlf.gradingscale2.entities.features.account.status.SyncMark
import de.felixlf.gradingscale2.uicomponents.account.AccountAvatarButton
import de.felixlf.gradingscale2.uicomponents.account.AccountRailItem
import de.felixlf.gradingscale2.uicomponents.account.SignInExpiredNotice
import de.felixlf.gradingscale2.uicomponents.account.UpdateAppNotice
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AccountButton(
    modifier: Modifier,
    onClick: () -> Unit,
    viewModel: AccountStatusViewModel = koinViewModel(),
) {
    val status by viewModel.uiState.collectAsStateWithLifecycle()
    AccountAvatarButton(indicator = status.indicator(), initial = status.initial(), onClick = onClick, modifier = modifier)
}

@Composable
internal fun AccountRailButton(
    modifier: Modifier,
    showLabel: Boolean,
    onClick: () -> Unit,
    viewModel: AccountStatusViewModel = koinViewModel(),
) {
    val status by viewModel.uiState.collectAsStateWithLifecycle()
    AccountRailItem(
        indicator = status.indicator(),
        initial = status.initial(),
        showLabel = showLabel,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
internal fun StatusNotice(
    modifier: Modifier,
    onSignInAgain: () -> Unit,
    onFinishDeletion: () -> Unit,
    onUpdate: (() -> Unit)?,
    viewModel: AccountStatusViewModel = koinViewModel(),
) {
    val status by viewModel.uiState.collectAsStateWithLifecycle()
    when (val shown = status) {
        is AccountStatusUIState.Expired ->
            SignInExpiredNotice(onSignInAgain = onSignInAgain, modifier = modifier, waitingChanges = shown.waitingChanges)
        is AccountStatusUIState.DeletionOpen -> DeletionOpenNotice(shown.notice, onFinishDeletion, modifier)
        is AccountStatusUIState.SignedIn -> if (shown.mark == SyncMark.UpdateNeeded) {
            UpdateAppNotice(waitingChanges = shown.waitingChanges, onUpdate = onUpdate, modifier = modifier)
        }
        AccountStatusUIState.Restoring, AccountStatusUIState.SignedOut -> Unit
    }
}
