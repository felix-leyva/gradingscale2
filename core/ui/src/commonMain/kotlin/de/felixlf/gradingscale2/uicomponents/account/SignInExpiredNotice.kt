package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_expired_body
import de.felixlf.gradingscale2.core.ui.resources.account_expired_title
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowHeight
import org.jetbrains.compose.resources.stringResource

/**
 * Shown above a list while the sign-in is expired. Work goes on; only sync waits. In a window with little room for its
 * text ([isRoomForWholeNotice]) it says only that, not the rest: the title it stands under does not scroll.
 */
@Composable
fun SignInExpiredNotice(onSignInAgain: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        if (isRoomForWholeNotice()) WholeNotice(onSignInAgain) else CompactNotice(onSignInAgain)
    }
}

@Composable
private fun WholeNotice(onSignInAgain: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Title(MaterialTheme.typography.titleMedium)
            Text(text = stringResource(Res.string.account_expired_body), style = MaterialTheme.typography.bodyMedium)
            SignInAgainButton(onSignInAgain, Modifier.align(Alignment.End))
        }
    }
}

/** One line; the button wraps below the title where both do not fit. */
@Composable
private fun CompactNotice(onSignInAgain: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Title(MaterialTheme.typography.bodyMedium, Modifier.weight(1f))
        SignInAgainButton(onSignInAgain)
    }
}

@Composable
private fun Title(style: TextStyle, modifier: Modifier = Modifier) =
    Text(text = stringResource(Res.string.account_expired_title), style = style, modifier = modifier.semantics { heading() })

@Composable
private fun SignInAgainButton(onClick: () -> Unit, modifier: Modifier = Modifier) = TextButton(
    onClick = onClick,
    modifier = modifier,
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
) {
    Text(text = stringResource(Res.string.account_sign_in_again), textDecoration = TextDecoration.Underline)
}

/** Twice the text needs twice the height. */
@Composable
private fun isRoomForWholeNotice(): Boolean = currentWindowHeight() / LocalDensity.current.fontScale >= WholeNoticeMinHeight

private val WholeNoticeMinHeight = 480.dp

@Composable
private fun SignInExpiredNoticePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface { SignInExpiredNotice(onSignInAgain = {}, modifier = Modifier.padding(16.dp)) }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SignInExpiredNoticeLightPreview() = SignInExpiredNoticePreview(darkTheme = false)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SignInExpiredNoticeDarkPreview() = SignInExpiredNoticePreview(darkTheme = true)

@Preview(widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
private fun SignInExpiredNoticeCompactPreview() = SignInExpiredNoticePreview(darkTheme = false)
