package de.felixlf.gradingscale2.features.import.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_dialog_country_scale
import de.felixlf.gradingscale2.core.ui.resources.import_dialog_no_button
import de.felixlf.gradingscale2.core.ui.resources.import_dialog_percent
import de.felixlf.gradingscale2.core.ui.resources.import_dialog_title
import de.felixlf.gradingscale2.core.ui.resources.import_dialog_yes_button
import de.felixlf.gradingscale2.core.ui.resources.import_grade_save_error_message
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.country.localizedCountries
import de.felixlf.gradingscale2.utils.fractionToPercentText
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ImportDialog(
    gradeScale: GradeScaleDTO,
    saveFailed: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { ImportDialogContent(gradeScale = gradeScale, saveFailed = saveFailed) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(Res.string.import_dialog_yes_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.import_dialog_no_button))
            }
        },
    )
}

/**
 * Holds the title too and scrolls it with the grades: in the dialog's own title slot, large text on a phone held
 * sideways pushed everything else, buttons included, off screen.
 */
@Composable
internal fun ImportDialogContent(
    gradeScale: GradeScaleDTO,
    saveFailed: Boolean,
    modifier: Modifier = Modifier,
) {
    val source = remember(gradeScale) { gradeScale.catalogueSource() }
    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = stringResource(Res.string.import_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(
                    Res.string.import_dialog_country_scale,
                    localizedCountries().shownName(gradeScale.country),
                    gradeScale.gradeScaleName,
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            // Before the grades: after a table of 51 rows nobody would see it.
            source?.let { CatalogueSourceLine(it) }
            Spacer(modifier = Modifier.height(8.dp))
            gradeScale.grades.forEach { grade -> GradeRow(grade) }
        }
        // Outside the scroll area, so it shows wherever the preview is scrolled to.
        if (saveFailed) SaveFailedMessage()
    }
}

@Composable
private fun GradeRow(grade: GradeDTO) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = grade.gradeName,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(Res.string.import_dialog_percent, grade.percentage.fractionToPercentText().localizedDecimals()),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SaveFailedMessage() {
    Text(
        text = stringResource(Res.string.import_grade_save_error_message),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@FormFactorPreviews
@Preview
@Composable
private fun ImportDialogPreview() = AppTheme {
    ImportDialog(
        gradeScale = previewGradeScale,
        saveFailed = false,
        onConfirm = {},
        onDismiss = {},
    )
}

@FormFactorPreviews
@Composable
private fun ImportDialogWithSourcePreview() = AppTheme {
    ImportDialog(
        gradeScale = previewGradeScale.copy(
            grades = (0..50).map { GradeDTO("Grade ${it + 1}", 1.0 - it / 50.0) },
            source = "https://www.ihk.de/heilbronn-franken/pruefungen",
            checked = "2026-12-30",
        ),
        saveFailed = false,
        onConfirm = {},
        onDismiss = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun ImportDialogContentSaveFailedPreview() = AppTheme {
    ImportDialogContent(gradeScale = previewGradeScale, saveFailed = true)
}

private val previewGradeScale = GradeScaleDTO(
    country = "Germany",
    gradeScaleName = "Standard High School (1-6)",
    grades = listOf(
        GradeDTO("1", 0.90),
        GradeDTO("2", 0.80),
        GradeDTO("3", 0.70),
        GradeDTO("4", 0.60),
        GradeDTO("5", 0.40),
        GradeDTO("6", 0.0),
    ),
)
