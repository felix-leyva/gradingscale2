package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_saving
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "✓ Saved" / "Saving…" / "! Not saved" (error) for the current student (#22 OQ-11), announced politely when it changes. */
@Composable
internal fun GradingSaveStatusLabel(saveStatus: GradingSaveStatus, modifier: Modifier = Modifier) {
    val color = if (saveStatus == GradingSaveStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = iconFor(saveStatus), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text = stringResource(textFor(saveStatus)), style = desktopTextStyle(12, 16), color = color)
    }
}

private fun iconFor(saveStatus: GradingSaveStatus): ImageVector = when (saveStatus) {
    GradingSaveStatus.Saved -> Icons.Rounded.Check
    GradingSaveStatus.Saving -> Icons.Rounded.Sync
    GradingSaveStatus.Failed -> Icons.Rounded.ErrorOutline
}

private fun textFor(saveStatus: GradingSaveStatus): StringResource = when (saveStatus) {
    GradingSaveStatus.Saved -> Res.string.rubric_grading_desktop_saved
    GradingSaveStatus.Saving -> Res.string.rubric_grading_desktop_saving
    GradingSaveStatus.Failed -> Res.string.rubric_grading_desktop_not_saved
}

@Composable
private fun GradingSaveStatusLabelsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GradingSaveStatus.entries.forEach { GradingSaveStatusLabel(saveStatus = it) }
        }
    }
}

@Preview
@Composable
private fun GradingSaveStatusLabelLightPreview() = GradingSaveStatusLabelsPreview(darkTheme = false)

@Preview
@Composable
private fun GradingSaveStatusLabelDarkPreview() = GradingSaveStatusLabelsPreview(darkTheme = true)
