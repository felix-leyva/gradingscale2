package de.felixlf.gradingscale2.features.rubric.editor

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
import de.felixlf.gradingscale2.entities.features.rubric.editor.SaveStatus
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Phone header's "✓ Saved" / "Saving…" / "Not saved" (12 sp onSurfaceVariant; Failed in error colours). */
@Composable
internal fun SaveStatusLabel(status: SaveStatus, modifier: Modifier = Modifier) {
    val color = if (status == SaveStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (status) {
            SaveStatus.Saved -> Icon(Icons.Rounded.Check, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            SaveStatus.Failed -> Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            SaveStatus.Pending -> Unit
        }
        Text(
            text = stringResource(
                when (status) {
                    SaveStatus.Saved -> Res.string.rubric_editor_saved
                    SaveStatus.Pending -> Res.string.rubric_editor_saving
                    SaveStatus.Failed -> Res.string.rubric_editor_not_saved
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun SaveStatusLabelPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SaveStatus.entries.forEach { SaveStatusLabel(status = it) }
        }
    }
}

@Preview
@Composable
private fun SaveStatusLabelLightPreview() = SaveStatusLabelPreview(darkTheme = false)

@Preview
@Composable
private fun SaveStatusLabelDarkPreview() = SaveStatusLabelPreview(darkTheme = true)
