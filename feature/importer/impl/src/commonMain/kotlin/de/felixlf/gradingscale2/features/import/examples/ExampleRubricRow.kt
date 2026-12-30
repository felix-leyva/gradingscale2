package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_criterion_count
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource

@Composable
internal fun ExampleRubricRow(example: ExampleRubric, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(text = example.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = pluralStringResource(
                        Res.plurals.example_rubric_criterion_count,
                        example.criteria.size,
                        example.criteria.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ExampleRubricRowPreview() = AppTheme(darkTheme = false) {
    ExampleRubricRow(ExamplePreviewData.oralPresentation, onClick = {})
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ExampleRubricRowHugePreview() = AppTheme(darkTheme = true) {
    ExampleRubricRow(ExamplePreviewData.oralPresentation, onClick = {})
}
