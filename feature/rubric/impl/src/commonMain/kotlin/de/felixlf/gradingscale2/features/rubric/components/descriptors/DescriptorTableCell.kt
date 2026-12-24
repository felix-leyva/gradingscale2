package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_fallback
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.utils.onPreviewTab
import org.jetbrains.compose.resources.stringResource

internal val DescriptorTableCellMargin = 6.dp

/**
 * One cell: view text / italic fallback, or DescriptorTextArea(style = Cell) with Modifier.onPreviewTab(), so Tab moves
 * focus (row-major composition order → next cell; Shift+Tab → previous) instead of inserting '\t'.
 * a11y: "<criterion>, <level>" + ", empty" when blank, or ": <descriptor>" in view mode.
 */
@Composable
internal fun DescriptorTableCell(
    text: String,
    column: DescriptorLevelColumn,
    criterionName: String,
    isEditing: Boolean,
    onTextChange: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    focusRequested: Boolean = false,
    onFocusRequested: () -> Unit = {},
) {
    val contentDescription = descriptorCellContentDescription(criterionName, column, text, isEditing)
    if (isEditing) {
        DescriptorTextArea(
            value = text,
            onValueChange = onTextChange,
            placeholder = descriptorPlaceholderText(column),
            style = DescriptorTextAreaStyle.Cell,
            contentDescription = contentDescription,
            modifier = modifier.padding(DescriptorTableCellMargin).onPreviewTab(),
            focusRequested = focusRequested,
            onFocusRequested = onFocusRequested,
        )
    } else {
        ViewCell(
            text = text,
            levelName = column.name,
            modifier = modifier
                .padding(DescriptorTableCellMargin)
                .semantics(mergeDescendants = true) { this.contentDescription = contentDescription },
        )
    }
}

@Composable
private fun ViewCell(text: String, levelName: String, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val cellTextStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp)
    Column(
        modifier = modifier.fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (text.isBlank()) {
            Text(text = levelName, style = cellTextStyle, fontStyle = FontStyle.Italic, color = colorScheme.onSurfaceVariant)
            Text(
                text = stringResource(Res.string.rubric_descriptors_fallback),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = colorScheme.onSurfaceVariant,
            )
        } else {
            Text(text = text, style = cellTextStyle, color = colorScheme.onSurface)
        }
    }
}

@Composable
private fun DescriptorTableCellPreview(darkTheme: Boolean, isEditing: Boolean) = AppTheme(darkTheme = darkTheme) {
    val column = DescriptorPreviewData.germanModel.columns[1]
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Row {
            DescriptorTableCell(
                text = "",
                column = column,
                criterionName = "Accents",
                isEditing = isEditing,
                modifier = Modifier.width(160.dp),
            )
            DescriptorTableCell(
                text = "Accents placed as expected; few slips.",
                column = column,
                criterionName = "Accents",
                isEditing = isEditing,
                modifier = Modifier.width(160.dp),
            )
        }
    }
}

@Preview
@Composable
private fun DescriptorTableCellViewLightPreview() = DescriptorTableCellPreview(darkTheme = false, isEditing = false)

@Preview
@Composable
private fun DescriptorTableCellEditDarkPreview() = DescriptorTableCellPreview(darkTheme = true, isEditing = true)
