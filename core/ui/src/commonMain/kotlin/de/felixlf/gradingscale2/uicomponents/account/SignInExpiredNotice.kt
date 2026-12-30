package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_expired_body
import de.felixlf.gradingscale2.core.ui.resources.account_expired_body_waiting
import de.felixlf.gradingscale2.core.ui.resources.account_expired_title
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Shown above a list while the sign-in is expired. Work goes on; only sync waits. */
@Composable
fun SignInExpiredNotice(onSignInAgain: () -> Unit, modifier: Modifier = Modifier, waitingChanges: Int = 0) = AccountNotice(
    title = stringResource(Res.string.account_expired_title),
    body = if (waitingChanges > 0) {
        pluralStringResource(Res.plurals.account_expired_body_waiting, waitingChanges, waitingChanges)
    } else {
        stringResource(Res.string.account_expired_body)
    },
    action = stringResource(Res.string.account_sign_in_again),
    onAction = onSignInAgain,
    modifier = modifier,
)

@Composable
private fun SignInExpiredNoticePreview(darkTheme: Boolean, waitingChanges: Int = 4) = AppTheme(darkTheme = darkTheme) {
    Surface { SignInExpiredNotice(onSignInAgain = {}, modifier = Modifier.padding(16.dp), waitingChanges = waitingChanges) }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SignInExpiredNoticeLightPreview() = SignInExpiredNoticePreview(darkTheme = false)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SignInExpiredNoticeDarkPreview() = SignInExpiredNoticePreview(darkTheme = true, waitingChanges = 0)

@Preview(widthDp = 320, heightDp = 844, fontScale = 2f)
@Composable
private fun SignInExpiredNoticeCompactPreview() = SignInExpiredNoticePreview(darkTheme = false)
