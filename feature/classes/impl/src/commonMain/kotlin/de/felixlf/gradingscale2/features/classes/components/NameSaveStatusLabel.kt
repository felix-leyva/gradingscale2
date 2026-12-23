package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_saving
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * "✓ Saved" / "Saving…" / "Not saved" next to an auto-saving name (12 sp, polite live region). The class page
 * says it in its title instead ([nameSaveStatusText]).
 */
@Composable
internal fun NameSaveStatusLabel(status: NameSaveStatus, modifier: Modifier = Modifier) {
    val color = if (status == NameSaveStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (status) {
            NameSaveStatus.Saved -> Icon(Icons.Rounded.Check, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            NameSaveStatus.Failed -> Icon(
                Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp),
            )
            NameSaveStatus.Pending -> Unit
        }
        Text(
            text = nameSaveStatusText(status),
            style = MaterialTheme.typography.bodySmall,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
internal fun nameSaveStatusText(status: NameSaveStatus): String = stringResource(
    when (status) {
        NameSaveStatus.Saved -> Res.string.rubric_editor_saved
        NameSaveStatus.Pending -> Res.string.rubric_editor_saving
        NameSaveStatus.Failed -> Res.string.rubric_editor_not_saved
    },
)

@Composable
private fun NameSaveStatusLabelPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NameSaveStatus.entries.forEach { NameSaveStatusLabel(status = it) }
        }
    }
}

@Preview
@Composable
private fun NameSaveStatusLabelLightPreview() = NameSaveStatusLabelPreview(darkTheme = false)

@Preview
@Composable
private fun NameSaveStatusLabelDarkPreview() = NameSaveStatusLabelPreview(darkTheme = true)
