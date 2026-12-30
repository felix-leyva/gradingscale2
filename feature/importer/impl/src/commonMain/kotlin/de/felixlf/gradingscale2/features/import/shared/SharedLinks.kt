package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_link_count
import de.felixlf.gradingscale2.core.ui.resources.moderation_list_title
import de.felixlf.gradingscale2.core.ui.resources.shared_rules_link
import de.felixlf.gradingscale2.features.import.components.PrivacyPolicyLink
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The end of the shared list: the sharing rules, what is hidden and blocked ([hiddenAndBlocked] counts it), and the privacy
 * policy. A null callback offers no link.
 */
@Composable
internal fun SharedLinks(
    onSharingRules: (() -> Unit)?,
    onHiddenAndBlocked: (() -> Unit)?,
    hiddenAndBlocked: Int,
    modifier: Modifier = Modifier,
) {
    FlowRow(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        onSharingRules?.let {
            TextButton(onClick = it) { Text(stringResource(Res.string.shared_rules_link)) }
        }
        onHiddenAndBlocked?.let {
            TextButton(onClick = it) {
                Text(
                    if (hiddenAndBlocked == 0) {
                        stringResource(Res.string.moderation_list_title)
                    } else {
                        stringResource(Res.string.moderation_list_link_count, hiddenAndBlocked)
                    },
                )
            }
        }
        PrivacyPolicyLink()
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharedLinksPreview() = AppTheme(darkTheme = false) {
    Surface { SharedLinks(onSharingRules = {}, onHiddenAndBlocked = {}, hiddenAndBlocked = 2) }
}
