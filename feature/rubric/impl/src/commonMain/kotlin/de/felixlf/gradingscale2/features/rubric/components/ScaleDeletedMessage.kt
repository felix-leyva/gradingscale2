package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_deleted_locked
import de.felixlf.gradingscale2.core.ui.resources.rubric_scale_deleted
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The grading scale of the rubric does not exist any more. Above the fields, not at the scale: it explains why the wizard
 * is back at step 1 and why the levels of the editor are gone, also on screens that must scroll. [isScaleLocked] = no
 * other scale can be chosen, because grades already use the deleted one.
 */
@Composable
internal fun ScaleDeletedMessage(modifier: Modifier = Modifier, isScaleLocked: Boolean = false) = Text(
    text = stringResource(if (isScaleLocked) Res.string.rubric_editor_scale_deleted_locked else Res.string.rubric_scale_deleted),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.error,
    modifier = modifier,
)

@Composable
private fun ScaleDeletedMessagePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ScaleDeletedMessage()
            ScaleDeletedMessage(isScaleLocked = true)
        }
    }
}

@Preview(widthDp = 328)
@Composable
private fun ScaleDeletedMessageLightPreview() = ScaleDeletedMessagePreview(darkTheme = false)

@Preview(widthDp = 288, fontScale = 2f)
@Composable
private fun ScaleDeletedMessageHugeFontDarkPreview() = ScaleDeletedMessagePreview(darkTheme = true)
