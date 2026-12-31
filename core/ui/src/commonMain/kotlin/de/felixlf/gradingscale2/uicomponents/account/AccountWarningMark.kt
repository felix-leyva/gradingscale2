package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * The mark on the gear of the settings: amber to look at, red needs the teacher, each with a shape of its own. The other
 * states draw nothing, because on a gear they would read as the state of the settings. It is a state and no name, so that
 * the button around it keeps its own name for screen readers.
 */
@Composable
fun AccountWarningMark(indicator: AccountIndicator, modifier: Modifier = Modifier) {
    val state = accountWarningState(indicator) ?: return
    val spoken = modifier.semantics { stateDescription = state }
    if (indicator == AccountIndicator.ToLookAt) {
        AccountMarkCircle(
            Icons.Outlined.ErrorOutline,
            MaterialTheme.rubricColors.warningContainer,
            MaterialTheme.rubricColors.onWarningContainer,
            spoken,
        )
    } else {
        AccountMarkCircle(Icons.Filled.PriorityHigh, MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError, spoken)
    }
}

@Composable
private fun AccountMarkCircle(icon: ImageVector, container: Color, content: Color, modifier: Modifier) {
    Surface(modifier = modifier.size(16.dp), shape = CircleShape, color = container, contentColor = content) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(2.dp))
    }
}

@Composable
private fun AccountWarningMarksPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccountIndicator.entries.forEach { AccountWarningMark(it) }
        }
    }
}

@Preview
@Composable
private fun AccountWarningMarksLightPreview() = AccountWarningMarksPreview(darkTheme = false)

@Preview
@Composable
private fun AccountWarningMarksDarkPreview() = AccountWarningMarksPreview(darkTheme = true)
