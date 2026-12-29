package de.felixlf.gradingscale2.features.list.exportdialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_dialog_title
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_subtitle
import de.felixlf.gradingscale2.entities.features.export.ExportExamTableUIState
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.export.ExportSaveErrorText
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

/** The grade table, its options and the ways to take it along. Everything scrolls where text is large or the window is low. */
@Composable
internal fun ExportExamTableDialogContent(
    uiState: ExportExamTableUIState,
    layout: AdaptiveLayout,
    modifier: Modifier = Modifier,
    onTogglePercentage: () -> Unit = {},
    onToggleRange: () -> Unit = {},
    onToggleSortDescending: () -> Unit = {},
    onCopyWord: () -> Unit = {},
    onCopyTsv: () -> Unit = {},
    onSaveFile: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            // A sheet has its handle above.
            .padding(start = 24.dp, top = if (layout == AdaptiveLayout.Phone) 0.dp else 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DialogTitle(subtitle = subtitleText(uiState))
        ExportOptionsChips(
            includePercentage = uiState.includePercentage,
            showAsRange = uiState.showAsRange,
            sortDescending = uiState.sortDescending,
            onTogglePercentage = onTogglePercentage,
            onToggleRange = onToggleRange,
            onToggleSortDescending = onToggleSortDescending,
        )
        ExportPreviewTable(
            rows = uiState.rows,
            headers = uiState.headers,
            includePercentage = uiState.includePercentage,
            showAsRange = uiState.showAsRange,
        )
        uiState.saveFailure?.let { ExportSaveErrorText(it) }
        ExportDialogActionButtons(
            layout = layout,
            enabled = uiState.canExport,
            onCopyWord = onCopyWord,
            onCopyTsv = onCopyTsv,
            onSaveFile = onSaveFile,
            onClose = onDismiss,
        )
    }
}

@Composable
private fun subtitleText(uiState: ExportExamTableUIState): String = if (uiState.hasScale) {
    stringResource(Res.string.gradescale_export_subtitle, uiState.scaleName, uiState.totalPoints.stringWithDecimals().localizedDecimals())
} else {
    ""
}

@Composable
private fun DialogTitle(subtitle: String) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
        text = stringResource(Res.string.gradescale_export_dialog_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
    if (subtitle.isNotEmpty()) {
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@FormFactorPreviews
@Preview
@Composable
private fun ExportExamTableDialogContentPreview(
    @PreviewParameter(ExportExamTablePreviewParameterProvider::class) state: ExportExamTableUIState,
) = AppTheme {
    Surface { ExportExamTableDialogContent(uiState = state, layout = currentAdaptiveLayout()) }
}
