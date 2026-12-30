package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** Beside the action, large text would leave a column of single words. */
private const val LARGE_FONT_SCALE = 1.5f

/** One person or item, and its one action, which names it for a screen reader. */
@Composable
internal fun HiddenAndBlockedRow(
    icon: ImageVector,
    title: String,
    about: String,
    actionText: String,
    actionDescription: String,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isTextLarge = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    val action = @Composable { modifier: Modifier ->
        TextButton(
            onClick = onAction,
            modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = actionDescription },
        ) {
            Text(actionText)
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge)
                Text(text = about, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                if (isTextLarge) action(Modifier.align(Alignment.End))
            }
            if (!isTextLarge) action(Modifier)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun HiddenAndBlockedRowPreview() = AppTheme(darkTheme = false) {
    HiddenAndBlockedRow(Icons.Outlined.Person, "R. Klein", "Blocked from “Oral exam, year 9” · 29 Dec", "Unblock", "Unblock R. Klein") {}
}
