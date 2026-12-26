package de.felixlf.gradingscale2.features.account.status

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIState
import de.felixlf.gradingscale2.uicomponents.account.AccountAvatarButton
import de.felixlf.gradingscale2.uicomponents.account.AccountRailItem
import de.felixlf.gradingscale2.uicomponents.account.SignInExpiredNotice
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
internal fun ExpiredNotice(
    modifier: Modifier,
    onSignInAgain: () -> Unit,
    viewModel: AccountStatusViewModel = koinViewModel(),
) {
    val status by viewModel.uiState.collectAsStateWithLifecycle()
    if (status is AccountStatusUIState.Expired) {
        SignInExpiredNotice(onSignInAgain = onSignInAgain, modifier = modifier)
    }
}
