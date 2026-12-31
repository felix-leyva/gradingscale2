package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_cancel
import de.felixlf.gradingscale2.core.ui.resources.export_criteria
import de.felixlf.gradingscale2.core.ui.resources.export_criteria_note
import de.felixlf.gradingscale2.core.ui.resources.export_evaluation_scope
import de.felixlf.gradingscale2.core.ui.resources.export_results_title
import de.felixlf.gradingscale2.core.ui.resources.export_unfinished_note
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationExportUIState
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationTable
import de.felixlf.gradingscale2.entities.features.gradeexport.TableTexts
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/** What will be saved, and the two ways to take it along. Everything scrolls where text is large or the window is low. */
@Composable
internal fun EvaluationExportContent(
    uiState: EvaluationExportUIState,
    texts: TableTexts,
    layout: AdaptiveLayout,
    modifier: Modifier = Modifier,
    onToggleCriteria: () -> Unit = {},
    onSave: () -> Unit = {},
    onCopy: () -> Unit = {},
    onRetry: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    val grades = uiState.grades
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(exportContentPadding(layout)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExportWindowTitle(
            title = stringResource(Res.string.export_results_title),
            subtitle = grades?.let {
                stringResource(Res.string.export_evaluation_scope, nameOrMissing(it.evaluationName), nameOrMissing(it.className))
            }.orEmpty(),
        )
        if (!uiState.hasReadFailed) CriteriaChip(isSelected = uiState.showsCriteria, onToggle = onToggleCriteria)
        grades?.let {
            GradeTablePreview(
                remember(it, uiState.showsCriteria, texts, uiState.rounding) {
                    EvaluationTable.of(it, uiState.showsCriteria, texts, uiState.rounding)
                },
            )
        }
        if (uiState.hasReadFailed) ReadFailedLine(onRetry = onRetry)
        TableExportErrorText(uiState.error)
        EvaluationExportFooter(uiState = uiState, layout = layout, onSave = onSave, onCopy = onCopy, onCancel = onCancel)
    }
}

@Composable
private fun EvaluationExportFooter(
    uiState: EvaluationExportUIState,
    layout: AdaptiveLayout,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onCancel: () -> Unit,
) {
    val buttons: @Composable (Modifier) -> Unit = { modifier ->
        TableDeliveryButtons(layout = layout, enabled = uiState.canDeliver, onSave = onSave, onCopy = onCopy, modifier = modifier)
    }
    when (layout) {
        AdaptiveLayout.Phone -> {
            val note = if (uiState.showsCriteria) Res.string.export_criteria_note else Res.string.export_unfinished_note
            if (!uiState.hasReadFailed) ExportNote(stringResource(note))
            buttons(Modifier)
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ExportNote(stringResource(Res.string.export_unfinished_note), modifier = Modifier.weight(1f).widthIn(min = 160.dp))
            TextButton(onClick = onCancel) { Text(stringResource(Res.string.export_cancel)) }
            buttons(Modifier)
        }
    }
}

@Composable
private fun CriteriaChip(isSelected: Boolean, onToggle: () -> Unit) {
    FilterChip(
        selected = isSelected,
        onClick = onToggle,
        label = { Text(stringResource(Res.string.export_criteria)) },
        leadingIcon = if (isSelected) {
            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

@Composable
private fun EvaluationExportContentPreview(darkTheme: Boolean, layout: AdaptiveLayout, uiState: EvaluationExportUIState) =
    AppTheme(darkTheme = darkTheme) {
        Surface { EvaluationExportContent(uiState = uiState, texts = GradeExportPreviewData.texts, layout = layout) }
    }

@Preview(widthDp = 390)
@Composable
private fun EvaluationExportContentPhonePreview() =
    EvaluationExportContentPreview(darkTheme = false, layout = AdaptiveLayout.Phone, uiState = GradeExportPreviewData.evaluation)

@Preview(widthDp = 390)
@Composable
private fun EvaluationExportContentErrorDarkPreview() =
    EvaluationExportContentPreview(darkTheme = true, layout = AdaptiveLayout.Phone, uiState = GradeExportPreviewData.evaluationNotSaved)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationExportContentHugeFontPreview() =
    EvaluationExportContentPreview(darkTheme = false, layout = AdaptiveLayout.Phone, uiState = GradeExportPreviewData.evaluation)

@Preview(widthDp = 920)
@Composable
private fun EvaluationExportContentDesktopPreview() =
    EvaluationExportContentPreview(darkTheme = false, layout = AdaptiveLayout.Desktop, uiState = GradeExportPreviewData.evaluation)
