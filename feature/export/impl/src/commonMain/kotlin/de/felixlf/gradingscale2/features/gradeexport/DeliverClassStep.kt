package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_class_back
import de.felixlf.gradingscale2.core.ui.resources.export_class_chosen
import de.felixlf.gradingscale2.core.ui.resources.export_class_table
import de.felixlf.gradingscale2.core.ui.resources.export_grades_title
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Second step: the table is made, only the way out is missing. */
@Composable
internal fun DeliverClassStep(
    uiState: ClassExportUIState,
    layout: AdaptiveLayout,
    modifier: Modifier = Modifier,
    onSave: () -> Unit = {},
    onCopy: () -> Unit = {},
    onRetry: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(exportContentPadding(layout)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExportWindowTitle(
            title = stringResource(Res.string.export_grades_title),
            subtitle = pluralStringResource(
                Res.plurals.export_class_chosen,
                uiState.evaluations.size,
                nameOrMissing(uiState.className),
                uiState.selectedCount,
                uiState.evaluations.size,
            ),
        )
        ExportNote(stringResource(Res.string.export_class_table))
        if (uiState.hasReadFailed) ReadFailedLine(onRetry = onRetry)
        TableExportErrorText(uiState.error)
        when (layout) {
            AdaptiveLayout.Phone -> {
                TableDeliveryButtons(layout = layout, enabled = uiState.canDeliver, onSave = onSave, onCopy = onCopy)
                BackButton(enabled = !uiState.isBusy, onBack = onBack, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            AdaptiveLayout.Desktop -> Row(verticalAlignment = Alignment.CenterVertically) {
                BackButton(enabled = !uiState.isBusy, onBack = onBack)
                TableDeliveryButtons(
                    layout = layout,
                    enabled = uiState.canDeliver,
                    onSave = onSave,
                    onCopy = onCopy,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BackButton(enabled: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onBack, enabled = enabled, modifier = modifier) { Text(stringResource(Res.string.export_class_back)) }
}

@Composable
private fun DeliverClassStepPreview(darkTheme: Boolean, layout: AdaptiveLayout, uiState: ClassExportUIState) =
    AppTheme(darkTheme = darkTheme) {
        Surface { DeliverClassStep(uiState = uiState, layout = layout) }
    }

@Preview(widthDp = 390)
@Composable
private fun DeliverClassStepPhonePreview() =
    DeliverClassStepPreview(darkTheme = false, layout = AdaptiveLayout.Phone, uiState = GradeExportPreviewData.deliverClass)

@Preview(widthDp = 390)
@Composable
private fun DeliverClassStepReadFailedDarkPreview() =
    DeliverClassStepPreview(darkTheme = true, layout = AdaptiveLayout.Phone, uiState = GradeExportPreviewData.classNotRead)

@Preview(widthDp = 560)
@Composable
private fun DeliverClassStepDesktopPreview() =
    DeliverClassStepPreview(darkTheme = false, layout = AdaptiveLayout.Desktop, uiState = GradeExportPreviewData.deliverClass)
