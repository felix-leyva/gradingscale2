package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_expired_body
import de.felixlf.gradingscale2.core.ui.resources.account_expired_title
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Shown above a list while the sign-in is expired. Work goes on; only sync waits. */
@Composable
fun SignInExpiredNotice(onSignInAgain: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(Res.string.account_expired_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(text = stringResource(Res.string.account_expired_body), style = MaterialTheme.typography.bodyMedium)
                TextButton(
                    onClick = onSignInAgain,
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
                ) {
                    Text(text = stringResource(Res.string.account_sign_in_again), textDecoration = TextDecoration.Underline)
                }
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignInExpiredNoticeLightPreview() = AppTheme(darkTheme = false) {
    Surface { SignInExpiredNotice(onSignInAgain = {}, modifier = Modifier.padding(16.dp)) }
}

@Preview(widthDp = 390)
@Composable
private fun SignInExpiredNoticeDarkPreview() = AppTheme(darkTheme = true) {
    Surface { SignInExpiredNotice(onSignInAgain = {}, modifier = Modifier.padding(16.dp)) }
}
