package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_close_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_sheet_subtitle
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.scales
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Stateless body of the phone scale sheet: title, optional [subtitle], one card per scale ("Create a new scale" is
 * #18 OQ-9). The wizard explains that levels come later; the editor (#20) shows no subtitle, as on its board.
 */
@Composable
internal fun GradeScaleSheetContent(
    gradeScales: ImmutableList<GradeScale>,
    selectedId: String?,
    subtitle: String?,
    onSelect: (gradeScaleId: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.rubric_wizard_scale_label),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                subtitle?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(imageVector = Icons.Default.Close, contentDescription = stringResource(Res.string.rubric_wizard_scale_close_cd))
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .selectableGroup()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            gradeScales.forEach { gradeScale ->
                GradeScaleOptionRow(
                    gradeScale = gradeScale,
                    isSelected = gradeScale.id == selectedId,
                    onClick = { onSelect(gradeScale.id) },
                )
            }
        }
    }
}

@Composable
private fun GradeScaleSheetContentPreview(darkTheme: Boolean, withSubtitle: Boolean = true) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradeScaleSheetContent(
            gradeScales = scales,
            selectedId = scales.first().id,
            subtitle = stringResource(Res.string.rubric_wizard_scale_sheet_subtitle).takeIf { withSubtitle },
            onSelect = {},
            onClose = {},
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradeScaleSheetContentLightPreview() = GradeScaleSheetContentPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun GradeScaleSheetContentDarkPreview() = GradeScaleSheetContentPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun GradeScaleSheetContentLargeFontPreview() = GradeScaleSheetContentPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun GradeScaleSheetContentEditorNoSubtitleDarkPreview() = GradeScaleSheetContentPreview(darkTheme = true, withSubtitle = false)
