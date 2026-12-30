package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_next
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_previous
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.gradingBackDescription
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleWithContext
import org.jetbrains.compose.resources.stringResource

/** The field hugs the name between these bounds, then wraps it (OQ-6 A: student names are never truncated). */
private val FIELD_MIN_WIDTH = 240.dp
private val FIELD_MAX_WIDTH = 360.dp

/** Where the title starts: the controls below line up with it. */
private val CONTROLS_START = 64.dp

/**
 * Sticky desktop header (board F6 of issue #68): back, evaluation name over its context line, the save status; below, the
 * student field with its dropdown and Previous / Next student (disabled with one student), then — pushed to the end —
 * the result chip, "Swap axes" and Export. The controls wrap.
 */
@Composable
internal fun GradingDesktopHeader(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TitleRow(uiState, onBack)
            ControlsRow(uiState, onCommand, onExport)
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun TitleRow(uiState: GradeStudentUIState, onBack: () -> Unit) {
    val showsEvaluation = !uiState.isLoading && !uiState.isMissing
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = gradingBackDescription(uiState.evaluationName),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        TitleWithContext(
            title = uiState.evaluationName.takeIf { showsEvaluation },
            context = if (showsEvaluation) desktopSubtitle(uiState) else null,
            layout = CriteriaTreeLayout.Desktop,
            modifier = Modifier.weight(1f),
        )
        if (uiState.shownResult != null) GradingSaveStatusLabel(uiState.saveStatus, syncWord = uiState.shownSyncWord)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlsRow(uiState: GradeStudentUIState, onCommand: (GradeStudentCommand) -> Unit, onExport: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = CONTROLS_START),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (uiState.canOpenStudentSheet) {
            GradingStudentField(
                uiState = uiState,
                onCommand = onCommand,
                modifier = Modifier.widthIn(min = FIELD_MIN_WIDTH, max = FIELD_MAX_WIDTH).width(IntrinsicSize.Max),
            )
        }
        StudentStepButtons(uiState.canSwitchStudent, onCommand)
        Spacer(modifier = Modifier.weight(1f))
        uiState.shownResult?.let { result ->
            GradingResultChip(result)
            GradingSwapAxesButton(onClick = { onCommand(GradeStudentCommand.SetAxesSwapped(!uiState.axesSwapped)) })
            GradingExportButton(onClick = onExport)
        }
    }
}

private val GradeStudentUIState.shownResult: GradingResultSummary? get() = result?.takeIf { showsGrading }

@Composable
private fun StudentStepButtons(enabled: Boolean, onCommand: (GradeStudentCommand) -> Unit) {
    StepButton(
        text = stringResource(Res.string.rubric_grading_desktop_previous),
        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        iconFirst = true,
        enabled = enabled,
    ) { onCommand(GradeStudentCommand.PreviousStudent) }
    StepButton(
        text = stringResource(Res.string.rubric_grading_desktop_next),
        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        iconFirst = false,
        enabled = enabled,
    ) { onCommand(GradeStudentCommand.NextStudent) }
}

/** Amber pill (board `--c-tertiary-container`): the chevron points the way the student changes. */
@Composable
private fun StepButton(text: String, icon: ImageVector, iconFirst: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.rubricColors.warningContainer,
            contentColor = MaterialTheme.rubricColors.onWarningContainer,
        ),
        contentPadding = if (iconFirst) PaddingValues(start = 10.dp, end = 16.dp) else PaddingValues(start = 16.dp, end = 10.dp),
    ) {
        if (iconFirst) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = text, style = desktopTextStyle(14, 20, FontWeight.Medium), modifier = Modifier.padding(horizontal = 4.dp))
        if (!iconFirst) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun GradingDesktopHeaderPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    GradingDesktopHeader(uiState = uiState, onCommand = {}, onBack = {}, onExport = {})
}

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderFinalPreview() = GradingDesktopHeaderPreview(darkTheme = false, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderFinalDarkPreview() = GradingDesktopHeaderPreview(darkTheme = true, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderProvisionalPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.lena,
)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderNothingGradedDarkPreview() =
    GradingDesktopHeaderPreview(darkTheme = true, uiState = GradingDesktopPreviewData.paul)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderSavingPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.annaSaving,
)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderNotSavedDarkPreview() =
    GradingDesktopHeaderPreview(darkTheme = true, uiState = GradingDesktopPreviewData.annaNotSaved)

@Preview(widthDp = 1440)
@Composable
private fun GradingDesktopHeaderSingleStudentPreview() =
    GradingDesktopHeaderPreview(darkTheme = false, uiState = GradingDesktopPreviewData.singleStudent)

@Preview(widthDp = 1000)
@Composable
private fun GradingDesktopHeaderLongNamesPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.longNames,
)

@Preview(widthDp = 1000)
@Composable
private fun GradingDesktopHeaderNarrowPreview() = GradingDesktopHeaderPreview(darkTheme = false, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440, fontScale = 1.3f)
@Composable
private fun GradingDesktopHeaderLargeFontPreview() = GradingDesktopHeaderPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.anna,
)
