package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_cancel
import de.felixlf.gradingscale2.core.ui.resources.data_export_classes
import de.felixlf.gradingscale2.core.ui.resources.data_export_evaluations
import de.felixlf.gradingscale2.core.ui.resources.data_export_everything_counts
import de.felixlf.gradingscale2.core.ui.resources.data_export_everything_uncounted
import de.felixlf.gradingscale2.core.ui.resources.data_export_grades_hint
import de.felixlf.gradingscale2.core.ui.resources.data_export_intro
import de.felixlf.gradingscale2.core.ui.resources.data_export_one_way
import de.felixlf.gradingscale2.core.ui.resources.data_export_rubrics
import de.felixlf.gradingscale2.core.ui.resources.data_export_students
import de.felixlf.gradingscale2.core.ui.resources.data_export_submit
import de.felixlf.gradingscale2.core.ui.resources.data_export_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_warning
import de.felixlf.gradingscale2.core.ui.resources.data_export_warning_title
import de.felixlf.gradingscale2.entities.features.dataexport.ExportKind
import de.felixlf.gradingscale2.entities.features.dataexport.ExportUIState
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentSetOf
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What to save, and what that means for the pupils. */
@Composable
internal fun ExportFormStep(
    uiState: ExportUIState,
    layout: AdaptiveLayout,
    onToggle: (ExportKind) -> Unit = {},
    onExport: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    ExportColumn(title = stringResource(Res.string.data_export_title)) {
        Text(
            text = stringResource(Res.string.data_export_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column {
            ExportKind.entries.forEach { kind ->
                ExportFileChoiceRow(
                    title = stringResource(fileLabelOf(kind)),
                    hint = hintOf(kind, uiState.summary),
                    isSelected = kind in uiState.selected,
                    enabled = !uiState.isBusy,
                    onToggle = { onToggle(kind) },
                )
            }
        }
        ExportNoticeCard(
            title = stringResource(Res.string.data_export_warning_title),
            text = stringResource(Res.string.data_export_warning),
            containerColor = MaterialTheme.rubricColors.warningContainer,
            contentColor = MaterialTheme.rubricColors.onWarningContainer,
        )
        Text(
            text = stringResource(Res.string.data_export_one_way),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExportStepButtons(
            layout = layout,
            primaryText = stringResource(Res.string.data_export_submit),
            onPrimary = onExport,
            isPrimaryEnabled = uiState.canExport,
            isBusy = uiState.isBusy,
            secondaryText = stringResource(Res.string.data_export_cancel),
            onSecondary = onCancel,
        )
    }
}

@Composable
private fun hintOf(kind: ExportKind, summary: ExportSummary?): String = when {
    kind == ExportKind.Grades -> stringResource(Res.string.data_export_grades_hint)
    summary == null -> stringResource(Res.string.data_export_everything_uncounted)
    else -> stringResource(
        Res.string.data_export_everything_counts,
        pluralStringResource(Res.plurals.data_export_rubrics, summary.rubrics, summary.rubrics),
        pluralStringResource(Res.plurals.data_export_classes, summary.classes, summary.classes),
        pluralStringResource(Res.plurals.data_export_students, summary.students, summary.students),
        pluralStringResource(Res.plurals.data_export_evaluations, summary.evaluations, summary.evaluations),
    )
}

@Preview(widthDp = 390)
@Composable
private fun ExportFormStepPreview() = AppTheme(darkTheme = false) {
    Surface { ExportFormStep(ExportUIState(summary = ExportPreviewData.summary), AdaptiveLayout.Phone) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ExportFormStepNothingChosenHugeFontDarkPreview() = AppTheme(darkTheme = true) {
    Surface { ExportFormStep(ExportUIState(selected = persistentSetOf()), AdaptiveLayout.Phone) }
}
