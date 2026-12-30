package de.felixlf.gradingscale2.features.list.exportdialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_file_grades
import de.felixlf.gradingscale2.core.ui.resources.export_file_points
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_column_grade
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_column_min_percentage
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_column_points_needed
import de.felixlf.gradingscale2.entities.features.export.ExportExamTableUIEvent
import de.felixlf.gradingscale2.entities.features.export.exportFileName
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableHeaders
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.utils.deviceDecimalSeparator
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import de.felixlf.gradingscale2.utils.normalizedDecimalSeparator
import de.felixlf.gradingscale2.utils.withDecimalSeparator
import org.jetbrains.compose.resources.stringResource

/** As on the board: the four buttons fit in one row. */
private val DialogWidth = 760.dp

/**
 * Stateful dialog allowing teachers to configure and export exam grade scale tables.
 */
@Composable
internal fun ExportExamTableDialog(
    gradeScale: GradeScale,
    totalPoints: Double,
    onDismiss: () -> Unit,
    viewModel: ExportExamTableViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gradeHeader = stringResource(Res.string.gradescale_list_column_grade)
    val pointsHeader = stringResource(Res.string.gradescale_list_column_points_needed)
    val percentageHeader = stringResource(Res.string.gradescale_list_column_min_percentage)

    LaunchedEffect(gradeScale, totalPoints, gradeHeader, pointsHeader, percentageHeader) {
        viewModel.sendCommand(ExportExamTableUIEvent.SetGradeScale(gradeScale))
        viewModel.sendCommand(ExportExamTableUIEvent.SetTotalPoints(totalPoints))
        viewModel.sendCommand(
            ExportExamTableUIEvent.SetHeaders(TableHeaders(gradeHeader, pointsHeader, percentageHeader)),
        )
    }

    LaunchedEffect(uiState.isDelivered) {
        if (uiState.isDelivered) {
            viewModel.sendCommand(ExportExamTableUIEvent.DismissHandled)
            onDismiss()
        }
    }

    // A file name belongs to the export, so it takes the device's separator and not the one of the screen.
    val pointsInName = uiState.totalPoints.stringWithDecimals()
        .withDecimalSeparator(normalizedDecimalSeparator(deviceDecimalSeparator()))
    val fileName = exportFileName(
        uiState.scaleName,
        stringResource(Res.string.export_file_points, pointsInName),
        fallback = stringResource(Res.string.export_file_grades),
    )
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss, maxWidth = DialogWidth) {
        ExportExamTableDialogContent(
            uiState = uiState,
            layout = layout,
            onTogglePercentage = { viewModel.sendCommand(ExportExamTableUIEvent.ToggleIncludePercentage) },
            onToggleRange = { viewModel.sendCommand(ExportExamTableUIEvent.ToggleShowAsRange) },
            onToggleSortDescending = { viewModel.sendCommand(ExportExamTableUIEvent.ToggleSortDescending) },
            onCopyWord = { viewModel.sendCommand(ExportExamTableUIEvent.CopyWordTable(deviceDecimalSeparator())) },
            onCopyTsv = { viewModel.sendCommand(ExportExamTableUIEvent.CopyTsvTable(deviceDecimalSeparator())) },
            onSaveFile = { viewModel.sendCommand(ExportExamTableUIEvent.SaveFile(fileName, deviceDecimalSeparator())) },
            onDismiss = onDismiss,
        )
    }
}
