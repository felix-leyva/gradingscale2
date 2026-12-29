package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_restore_scale
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_deleted_locked
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_deleted_locked_restorable
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_deleted_restorable
import de.felixlf.gradingscale2.core.ui.resources.rubric_scale_deleted
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The grading scale of the rubric does not exist any more. Above the fields, not at the scale: it explains why the wizard
 * is back at step 1 and why the levels of the editor are gone, also on screens that must scroll. [isScaleLocked] = no
 * other scale can be chosen, because grades already use the deleted one. Without [onRestore] nobody
 * knows the limits of the scale any more, or the screen does not offer it (wizard).
 */
@Composable
internal fun ScaleDeletedMessage(
    modifier: Modifier = Modifier,
    isScaleLocked: Boolean = false,
    onRestore: (() -> Unit)? = null,
    isRestoreEnabled: Boolean = true,
) = Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
        text = stringResource(scaleDeletedText(isScaleLocked, canRestore = onRestore != null)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
    if (onRestore != null) {
        OutlinedButton(onClick = onRestore, enabled = isRestoreEnabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.rubric_editor_restore_scale))
        }
    }
}

private fun scaleDeletedText(isScaleLocked: Boolean, canRestore: Boolean): StringResource = when {
    isScaleLocked && canRestore -> Res.string.rubric_editor_scale_deleted_locked_restorable
    isScaleLocked -> Res.string.rubric_editor_scale_deleted_locked
    canRestore -> Res.string.rubric_editor_scale_deleted_restorable
    else -> Res.string.rubric_scale_deleted
}

@Composable
private fun ScaleDeletedMessagePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ScaleDeletedMessage()
            ScaleDeletedMessage(isScaleLocked = true)
            ScaleDeletedMessage(onRestore = {})
            ScaleDeletedMessage(isScaleLocked = true, onRestore = {})
            ScaleDeletedMessage(isScaleLocked = true, onRestore = {}, isRestoreEnabled = false)
        }
    }
}

@Preview(widthDp = 328)
@Composable
private fun ScaleDeletedMessageLightPreview() = ScaleDeletedMessagePreview(darkTheme = false)

@Preview(widthDp = 288, fontScale = 2f)
@Composable
private fun ScaleDeletedMessageHugeFontDarkPreview() = ScaleDeletedMessagePreview(darkTheme = true)
