package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_exists_other_account
import de.felixlf.gradingscale2.core.ui.resources.account_not_confirmed_yet
import de.felixlf.gradingscale2.core.ui.resources.account_sent_again
import de.felixlf.gradingscale2.entities.features.account.signin.SignInNotice
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SignInNotice.text(): String = when (this) {
    SignInNotice.NotConfirmedYet -> stringResource(Res.string.account_not_confirmed_yet)
    SignInNotice.SentAgain -> stringResource(Res.string.account_sent_again)
    is SignInNotice.OtherAccount -> stringResource(Res.string.account_exists_other_account, expected)
}
