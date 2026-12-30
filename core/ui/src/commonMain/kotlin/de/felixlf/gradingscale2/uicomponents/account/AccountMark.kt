package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * The small mark on the account circle: green synced, a crossed-out cloud offline, amber to look at, red needs the teacher.
 * Each has a shape of its own, so none is told by colour alone. Draws nothing where there is nothing to say.
 */
@Composable
internal fun AccountMark(indicator: AccountIndicator, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    when (indicator) {
        AccountIndicator.Unknown, AccountIndicator.SignedOut, AccountIndicator.SignedIn -> Unit
        AccountIndicator.Synced -> Mark(Icons.Rounded.CloudDone, colors.primary, colors.onPrimary, modifier)
        AccountIndicator.Syncing -> Mark(Icons.Rounded.Sync, colors.surfaceContainerHighest, colors.onSurfaceVariant, modifier)
        AccountIndicator.Offline, AccountIndicator.Paused ->
            Mark(Icons.Rounded.CloudOff, colors.surfaceContainerHighest, colors.onSurfaceVariant, modifier)
        AccountIndicator.ToLookAt -> Mark(
            Icons.Outlined.ErrorOutline,
            MaterialTheme.rubricColors.warningContainer,
            MaterialTheme.rubricColors.onWarningContainer,
            modifier,
        )
        AccountIndicator.UpdateNeeded,
        AccountIndicator.EmailNotConfirmed,
        AccountIndicator.Expired,
        AccountIndicator.DeletionOpen,
        -> Mark(Icons.Filled.PriorityHigh, colors.error, colors.onError, modifier)
    }
}

@Composable
private fun Mark(icon: ImageVector, container: Color, content: Color, modifier: Modifier) {
    Surface(modifier = modifier.size(18.dp), shape = CircleShape, color = container, contentColor = content) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(2.dp))
    }
}

@Composable
private fun AccountMarksPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccountIndicator.entries.forEach { indicator ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AccountAvatar(indicator, initial = "F")
                    Text(accountLabel(indicator))
                }
            }
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun AccountMarksLightPreview() = AccountMarksPreview(darkTheme = false)

@Preview(widthDp = 320)
@Composable
private fun AccountMarksDarkPreview() = AccountMarksPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AccountMarksHugeFontPreview() = AccountMarksPreview(darkTheme = false)
