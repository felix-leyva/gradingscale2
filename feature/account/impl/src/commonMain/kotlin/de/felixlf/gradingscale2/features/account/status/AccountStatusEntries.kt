package de.felixlf.gradingscale2.features.account.status

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.settings_account
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIState
import de.felixlf.gradingscale2.entities.features.account.status.SyncMark
import de.felixlf.gradingscale2.uicomponents.WindowLinkRow
import de.felixlf.gradingscale2.uicomponents.account.AccountWarningMark
import de.felixlf.gradingscale2.uicomponents.account.SignInExpiredNotice
import de.felixlf.gradingscale2.uicomponents.account.UpdateAppNotice
import de.felixlf.gradingscale2.uicomponents.account.accountRowState
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** On the gear of the settings. */
@Composable
internal fun AccountStatusMark(viewModel: AccountStatusViewModel = koinViewModel()) {
    val status by viewModel.uiState.collectAsStateWithLifecycle()
    AccountWarningMark(status.indicator())
}

/** In the settings: the title never changes, only the state beside it. */
@Composable
internal fun AccountSettingsRow(onClick: () -> Unit, viewModel: AccountStatusViewModel = koinViewModel()) {
    val status by viewModel.uiState.collectAsStateWithLifecycle()
    WindowLinkRow(
        icon = Icons.Outlined.Person,
        title = stringResource(Res.string.settings_account),
        value = accountRowState(status.indicator()),
        onClick = onClick,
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
