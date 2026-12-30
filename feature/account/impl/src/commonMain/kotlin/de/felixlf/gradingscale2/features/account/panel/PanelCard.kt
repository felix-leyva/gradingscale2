package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/** A card of the panel: what it is about, what it means and, at most, one thing to tap. */
@Composable
internal fun PanelCard(
    icon: ImageVector,
    title: String,
    body: String?,
    tone: PanelCardTone = PanelCardTone.Calm,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val content = tone.contentColor()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = tone.containerColor(),
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = if (action == null) 12.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                if (body != null) Text(text = body, style = MaterialTheme.typography.bodyMedium)
                if (action != null) {
                    TextButton(
                        onClick = onAction,
                        colors = ButtonDefaults.textButtonColors(contentColor = content),
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(text = action, textDecoration = TextDecoration.Underline)
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelCardTone.containerColor(): Color = when (this) {
    PanelCardTone.Calm -> MaterialTheme.colorScheme.surfaceContainerHighest
    PanelCardTone.Attention -> MaterialTheme.rubricColors.warningContainer
    PanelCardTone.Problem -> MaterialTheme.colorScheme.errorContainer
}

@Composable
private fun PanelCardTone.contentColor(): Color = when (this) {
    PanelCardTone.Calm -> MaterialTheme.colorScheme.onSurface
    PanelCardTone.Attention -> MaterialTheme.rubricColors.onWarningContainer
    PanelCardTone.Problem -> MaterialTheme.colorScheme.onErrorContainer
}

@Preview(widthDp = 390)
@Composable
private fun PanelCardPreview() = AppTheme(darkTheme = false) {
    Surface { PanelCard(Icons.Outlined.ErrorOutline, "Title", "What it means.", PanelCardTone.Attention, action = "Look") }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelCardProblemDarkPreview() = AppTheme(darkTheme = true) {
    Surface { PanelCard(Icons.Outlined.ErrorOutline, "Title", "What it means.", PanelCardTone.Problem, action = "Do it") }
}
