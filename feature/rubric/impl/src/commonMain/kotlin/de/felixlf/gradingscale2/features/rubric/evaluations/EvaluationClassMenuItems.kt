package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_new_class_item
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Rows of the desktop class menu, last "+ New class…". Own file with previews, because popups do not render in them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EvaluationClassMenuItems(
    options: ImmutableList<EvaluationClassOption>,
    isNewClassEnabled: Boolean,
    onSelect: (classId: String) -> Unit,
    onNewClass: () -> Unit,
) {
    options.forEach { option ->
        DropdownMenuItem(
            text = { Text(text = classOptionText(option), style = MaterialTheme.typography.bodyLarge, color = classNameColor(option)) },
            onClick = { onSelect(option.classId) },
            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
        )
    }
    DropdownMenuItem(
        text = {
            Text(
                text = stringResource(Res.string.rubric_evaluation_new_class_item),
                style = MaterialTheme.typography.bodyLarge,
                // Unspecified takes the item's own disabled colour.
                color = if (isNewClassEnabled) MaterialTheme.colorScheme.primary else Color.Unspecified,
            )
        },
        onClick = onNewClass,
        enabled = isNewClassEnabled,
        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
    )
}

@Composable
private fun EvaluationClassMenuItemsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            EvaluationClassMenuItems(NewEvaluationPreviewData.boardClasses, isNewClassEnabled = true, onSelect = {}, onNewClass = {})
            EvaluationClassMenuItems(NewEvaluationPreviewData.markedClasses, isNewClassEnabled = false, onSelect = {}, onNewClass = {})
        }
    }
}

@Preview(widthDp = 512)
@Composable
private fun EvaluationClassMenuItemsLightPreview() = EvaluationClassMenuItemsPreview(darkTheme = false)

@Preview(widthDp = 512)
@Composable
private fun EvaluationClassMenuItemsDarkPreview() = EvaluationClassMenuItemsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationClassMenuItemsHugeFontPreview() = EvaluationClassMenuItemsPreview(darkTheme = false)
