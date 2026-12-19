package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.wizard.GradeScaleSummaryBuilder
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

private val OPTION_SHAPE = RoundedCornerShape(12.dp)

/** One scale card in the phone sheet: name + summary line; selected = primaryContainer with primary border + check. */
@Composable
internal fun GradeScaleOptionRow(
    gradeScale: GradeScale,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
        shape = OPTION_SHAPE,
        color = if (isSelected) colorScheme.primaryContainer else MaterialTheme.rubricColors.raisedCard,
        border = BorderStroke(1.dp, if (isSelected) colorScheme.primary else Color.Transparent),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val textColor = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = gradeScale.gradeScaleName, style = MaterialTheme.typography.bodyLarge, color = textColor)
                Text(
                    text = gradeScaleOptionText(GradeScaleSummaryBuilder.build(gradeScale)),
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor,
                )
            }
            if (isSelected) Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = textColor)
        }
    }
}

@Composable
private fun GradeScaleOptionRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GradeScaleOptionRow(gradeScale = LevelsPreviewData.grundschule, isSelected = true, onClick = {})
            GradeScaleOptionRow(gradeScale = LevelsPreviewData.kmk, isSelected = false, onClick = {})
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradeScaleOptionRowLightPreview() = GradeScaleOptionRowPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun GradeScaleOptionRowDarkPreview() = GradeScaleOptionRowPreview(darkTheme = true)
