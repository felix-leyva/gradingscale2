package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_none
import de.felixlf.gradingscale2.entities.features.rubric.wizard.GradeScaleSummaryBuilder
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.scales
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The Basics "Grading scale" field. Desktop: an exposed dropdown whose menu handles Esc itself (it only closes the
 * menu). Phone: the same anchor only asks the host to open the scale sheet, so [isExpanded] stays false there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeScaleField(
    gradeScales: ImmutableList<GradeScale>,
    selected: GradeScale?,
    isExpanded: Boolean,
    showsMenu: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (gradeScaleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.rubric_wizard_scale_label)
    val menuExpanded = showsMenu && isExpanded
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showsMenu) Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ExposedDropdownMenuBox(
            expanded = menuExpanded,
            onExpandedChange = { expanded -> if (gradeScales.isNotEmpty()) onExpandedChange(expanded) },
        ) {
            OutlinedTextField(
                value = selected?.gradeScaleName ?: stringResource(Res.string.rubric_wizard_scale_none),
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = if (showsMenu) null else ({ Text(label) }),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded) },
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = gradeScales.isNotEmpty()),
            )
            if (showsMenu) {
                ExposedDropdownMenu(expanded = menuExpanded, onDismissRequest = { onExpandedChange(false) }) {
                    gradeScales.forEach { gradeScale ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(text = gradeScale.gradeScaleName, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = gradeScaleOptionText(GradeScaleSummaryBuilder.build(gradeScale)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = {
                                onSelect(gradeScale.id)
                                onExpandedChange(false)
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeScaleFieldPreview(darkTheme: Boolean, showsMenu: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        GradeScaleField(
            gradeScales = scales,
            selected = scales.first(),
            isExpanded = false,
            showsMenu = showsMenu,
            onExpandedChange = {},
            onSelect = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradeScaleFieldPhoneLightPreview() = GradeScaleFieldPreview(darkTheme = false, showsMenu = false)

@Preview(widthDp = 680)
@Composable
private fun GradeScaleFieldDesktopDarkPreview() = GradeScaleFieldPreview(darkTheme = true, showsMenu = true)
