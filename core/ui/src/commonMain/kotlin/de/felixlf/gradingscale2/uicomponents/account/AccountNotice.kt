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
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowHeight

/**
 * What the teacher has to do about the account, above a list. Work goes on meanwhile. In a window with little room for its
 * [body] ([isRoomForWholeNotice]) it leaves that out: the title it stands under does not scroll. [action] is null where the
 * app can offer nothing to tap.
 */
@Composable
fun AccountNotice(title: String, body: String, action: String?, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        if (isRoomForWholeNotice()) WholeNotice(title, body, action, onAction) else CompactNotice(title, action, onAction)
    }
}

@Composable
private fun WholeNotice(title: String, body: String, action: String?, onAction: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = if (action == null) 16.dp else 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Title(title, MaterialTheme.typography.titleMedium)
            Text(text = body, style = MaterialTheme.typography.bodyMedium)
            if (action != null) ActionButton(action, onAction, Modifier.align(Alignment.End))
        }
    }
}

/** One line; the button wraps below the title where both do not fit. */
@Composable
private fun CompactNotice(title: String, action: String?, onAction: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Title(title, MaterialTheme.typography.bodyMedium, Modifier.weight(1f))
        if (action != null) ActionButton(action, onAction)
    }
}

@Composable
private fun Title(text: String, style: TextStyle, modifier: Modifier = Modifier) =
    Text(text = text, style = style, modifier = modifier.semantics { heading() })

@Composable
private fun ActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = TextButton(
    onClick = onClick,
    modifier = modifier,
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
) {
    Text(text = text, textDecoration = TextDecoration.Underline)
}

/** Twice the text needs twice the height. */
@Composable
private fun isRoomForWholeNotice(): Boolean = currentWindowHeight() / LocalDensity.current.fontScale >= WholeNoticeMinHeight

private val WholeNoticeMinHeight = 480.dp

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun AccountNoticePreview() = AppTheme(darkTheme = false) {
    Surface { AccountNotice("Title", "What it means.", "Do it", onAction = {}, modifier = Modifier.padding(16.dp)) }
}
