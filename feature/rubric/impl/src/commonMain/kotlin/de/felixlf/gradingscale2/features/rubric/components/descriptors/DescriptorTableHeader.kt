package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_done_editing
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_edit
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val TOGGLE_PADDING = PaddingValues(start = 12.dp, end = 16.dp)

/** Editor heading: title, "One row per criterion, one column per grade · x of y written" and the view/edit toggle. */
@Composable
internal fun DescriptorTableHeader(
    model: DescriptorEditorModel,
    isEditing: Boolean,
    onEditingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(Res.string.rubric_descriptors_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = descriptorTableMetaText(model),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        EditingToggle(isEditing = isEditing, onEditingChange = onEditingChange)
    }
}

@Composable
private fun EditingToggle(isEditing: Boolean, onEditingChange: (Boolean) -> Unit) {
    val rubricColors = MaterialTheme.rubricColors
    val colors = if (isEditing) {
        ButtonDefaults.buttonColors()
    } else {
        ButtonDefaults.buttonColors(containerColor = rubricColors.warningContainer, contentColor = rubricColors.onWarningContainer)
    }
    Button(
        onClick = { onEditingChange(!isEditing) },
        colors = colors,
        contentPadding = TOGGLE_PADDING,
        modifier = Modifier.heightIn(min = 40.dp),
    ) {
        Icon(
            imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(if (isEditing) Res.string.rubric_descriptors_done_editing else Res.string.rubric_descriptors_edit),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun DescriptorTableHeaderPreview(darkTheme: Boolean, model: DescriptorEditorModel, isEditing: Boolean) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            DescriptorTableHeader(model = model, isEditing = isEditing, modifier = Modifier.padding(16.dp))
        }
    }

@Preview(widthDp = 900)
@Composable
private fun DescriptorTableHeaderViewLightPreview() =
    DescriptorTableHeaderPreview(darkTheme = false, model = DescriptorPreviewData.germanModel, isEditing = false)

@Preview(widthDp = 900)
@Composable
private fun DescriptorTableHeaderEditingDarkPreview() =
    DescriptorTableHeaderPreview(darkTheme = true, model = DescriptorPreviewData.customModel, isEditing = true)

@Preview(widthDp = 900, fontScale = 2f)
@Composable
private fun DescriptorTableHeaderHugeFontPreview() =
    DescriptorTableHeaderPreview(darkTheme = false, model = DescriptorPreviewData.germanModel, isEditing = true)
