package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_blocked_damaged
import de.felixlf.gradingscale2.core.ui.resources.share_blocked_draft
import de.felixlf.gradingscale2.core.ui.resources.share_blocked_missing
import de.felixlf.gradingscale2.core.ui.resources.share_blocked_no_grades
import de.felixlf.gradingscale2.core.ui.resources.share_blocked_no_scale
import de.felixlf.gradingscale2.core.ui.resources.share_blocked_title
import de.felixlf.gradingscale2.core.ui.resources.share_blocked_unreadable
import de.felixlf.gradingscale2.core.ui.resources.share_close
import de.felixlf.gradingscale2.entities.features.sharing.ShareBlocker
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Says why this item cannot be shared, instead of a form that could only fail. */
@Composable
internal fun ShareBlockedContent(blocker: ShareBlocker, onClose: () -> Unit = {}, onMySharedItems: () -> Unit = {}) {
    ShareColumn(title = stringResource(Res.string.share_blocked_title)) {
        Text(text = stringResource(reasonOf(blocker)), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.share_close))
        }
        MySharedItemsButton(onClick = onMySharedItems)
    }
}

private fun reasonOf(blocker: ShareBlocker): StringResource = when (blocker) {
    ShareBlocker.Missing -> Res.string.share_blocked_missing
    ShareBlocker.Unreadable -> Res.string.share_blocked_unreadable
    ShareBlocker.Draft -> Res.string.share_blocked_draft
    ShareBlocker.NoScale -> Res.string.share_blocked_no_scale
    ShareBlocker.Damaged -> Res.string.share_blocked_damaged
    ShareBlocker.NoGrades -> Res.string.share_blocked_no_grades
}

@Preview(widthDp = 390)
@Composable
private fun ShareBlockedDraftPreview() = AppTheme(darkTheme = false) {
    Surface { ShareBlockedContent(blocker = ShareBlocker.Draft) }
}
