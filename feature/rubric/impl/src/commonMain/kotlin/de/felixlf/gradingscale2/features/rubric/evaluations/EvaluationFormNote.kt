package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_uses_class_note
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_uses_class_note_desktop
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/** Why there is no student list to fill in: plain text on the phone (board 60), an info box on the desktop (board 66). */
@Composable
internal fun EvaluationFormNote(layout: AdaptiveLayout, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    when (layout) {
        AdaptiveLayout.Phone -> Text(
            text = stringResource(Res.string.rubric_evaluation_uses_class_note),
            style = MaterialTheme.typography.bodySmall,
            color = color,
            modifier = modifier.padding(horizontal = 4.dp),
        )
        AdaptiveLayout.Desktop -> Row(
            modifier = modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(imageVector = Icons.Outlined.Info, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(Res.string.rubric_evaluation_uses_class_note_desktop),
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
        }
    }
}

@Composable
private fun EvaluationFormNotePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AdaptiveLayout.entries.forEach { layout -> EvaluationFormNote(layout) }
        }
    }
}

@Preview(widthDp = 512)
@Composable
private fun EvaluationFormNoteLightPreview() = EvaluationFormNotePreview(darkTheme = false)

@Preview(widthDp = 512)
@Composable
private fun EvaluationFormNoteDarkPreview() = EvaluationFormNotePreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationFormNoteHugeFontPreview() = EvaluationFormNotePreview(darkTheme = false)
