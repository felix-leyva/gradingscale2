package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_description
import de.felixlf.gradingscale2.core.ui.resources.account_expired_description
import de.felixlf.gradingscale2.core.ui.resources.account_label
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun accountLabel(indicator: AccountIndicator): String = stringResource(
    if (indicator == AccountIndicator.SignedOut) Res.string.account_sign_in else Res.string.account_label,
)

/** Says in words what the red mark says in colour. */
@Composable
internal fun accountDescription(indicator: AccountIndicator): String =
    when (indicator) {
        AccountIndicator.Expired -> stringResource(Res.string.account_expired_description)
        AccountIndicator.DeletionOpen -> stringResource(Res.string.account_deletion_description)
        AccountIndicator.Unknown, AccountIndicator.SignedOut, AccountIndicator.SignedIn -> accountLabel(indicator)
    }
